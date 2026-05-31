<?php

namespace App\Http\Controllers;

use App\Models\Order;
use App\Models\User;
use App\Models\Branch;
use App\Models\Product;
use Illuminate\Http\Request;

class AdminController extends Controller
{
    public function dashboard(Request $request)
    {
        $filter = $request->query('filter', 'week'); // 'day', 'week', 'month', 'year'
        
        $targetDate  = $request->query('date', today()->format('Y-m-d')); // 'YYYY-MM-DD'
        $targetMonth = (int) $request->query('month', now()->month);
        $targetYear  = (int) $request->query('year', now()->year);

        $totalTransaksi    = Order::where('status', 'selesai')->sum('total_harga');
        $totalPesanan      = Order::count();
        $totalCabang       = Branch::count();
        $totalPengguna     = User::where('role', 'customer')->count();
        $totalProduk       = Product::count();
        $cabangAktif       = Branch::where('status', 'active')->count();
        $cabangPending     = Branch::where('status', 'pending')->count();
        $pesananHariIni    = Order::whereDate('tanggal_order', today())->count();
        $pendapatanBulanIni = Order::where('status', 'selesai')
            ->whereMonth('tanggal_order', now()->month)
            ->sum('total_harga');

        // Helpers to translate dates and months to Indonesian
        $dayNamesIndoFull = [
            'Sunday' => 'Minggu',
            'Monday' => 'Senin',
            'Tuesday' => 'Selasa',
            'Wednesday' => 'Rabu',
            'Thursday' => 'Kamis',
            'Friday' => 'Jumat',
            'Saturday' => 'Sabtu'
        ];
        $monthNamesIndoFull = [
            1 => 'Januari', 2 => 'Februari', 3 => 'Maret', 4 => 'April',
            5 => 'Mei', 6 => 'Juni', 7 => 'Juli', 8 => 'Agustus',
            9 => 'September', 10 => 'Oktober', 11 => 'November', 12 => 'Desember'
        ];

        $periodLabel = '';

        // Fetch filtered revenue points
        if ($filter === 'day') {
            // Group by hour for the specific target date
            $rawPoints = Order::whereDate('tanggal_order', $targetDate)
                ->selectRaw('HOUR(tanggal_order) as label_key, 
                             SUM(case when status = "selesai" then total_harga else 0 end) as total_rev, 
                             COUNT(case when status = "selesai" then 1 else null end) as count_comp,
                             COUNT(case when status = "dibatalkan" then 1 else null end) as count_cancel')
                ->groupBy('label_key')
                ->orderBy('label_key')
                ->get();
            
            // Generate all 24 hours
            $weeklyRevenue = [];
            $mapped = [];
            foreach ($rawPoints as $p) {
                $mapped[$p->label_key] = $p;
            }
            for ($h = 0; $h < 24; $h++) {
                $label = sprintf("%02d:00", $h);
                $total = isset($mapped[$h]) ? (double)$mapped[$h]->total_rev : 0.0;
                $count = isset($mapped[$h]) ? (int)$mapped[$h]->count_comp : 0;
                $cancelled = isset($mapped[$h]) ? (int)$mapped[$h]->count_cancel : 0;
                $weeklyRevenue[] = [
                    'date' => $label,
                    'label' => $label,
                    'total' => $total,
                    'count' => $count,
                    'cancelled' => $cancelled,
                ];
            }

            // Create formatted Indonesian date for day label
            $carbon = \Carbon\Carbon::parse($targetDate);
            $englishDay = $carbon->format('l');
            $englishMonth = $carbon->format('n');
            $periodLabel = ($dayNamesIndoFull[$englishDay] ?? $englishDay) . ', ' . $carbon->day . ' ' . ($monthNamesIndoFull[$englishMonth] ?? '') . ' ' . $carbon->year;

        } elseif ($filter === 'month') {
            // Group by date for the specific target month and year
            $daysInMonth = cal_days_in_month(CAL_GREGORIAN, $targetMonth, $targetYear);
            $startDate = sprintf("%04d-%02d-01", $targetYear, $targetMonth);
            $endDate = sprintf("%04d-%02d-%02d", $targetYear, $targetMonth, $daysInMonth);

            $rawPoints = Order::whereBetween('tanggal_order', [$startDate . ' 00:00:00', $endDate . ' 23:59:59'])
                ->selectRaw('DATE_FORMAT(tanggal_order, "%Y-%m-%d") as label_key, 
                             SUM(case when status = "selesai" then total_harga else 0 end) as total_rev, 
                             COUNT(case when status = "selesai" then 1 else null end) as count_comp,
                             COUNT(case when status = "dibatalkan" then 1 else null end) as count_cancel')
                ->groupBy('label_key')
                ->orderBy('label_key')
                ->get();
            
            $weeklyRevenue = [];
            $mapped = [];
            foreach ($rawPoints as $p) {
                $mapped[$p->label_key] = $p;
            }
            
            for ($d = 1; $d <= $daysInMonth; $d++) {
                $key = sprintf("%04d-%02d-%02d", $targetYear, $targetMonth, $d);
                $label = sprintf("%02d", $d); // "untuk yang 1 bulan itu tanggal aja"
                $total = isset($mapped[$key]) ? (double)$mapped[$key]->total_rev : 0.0;
                $count = isset($mapped[$key]) ? (int)$mapped[$key]->count_comp : 0;
                $cancelled = isset($mapped[$key]) ? (int)$mapped[$key]->count_cancel : 0;
                $weeklyRevenue[] = [
                    'date' => $key,
                    'label' => $label,
                    'total' => $total,
                    'count' => $count,
                    'cancelled' => $cancelled,
                ];
            }

            $periodLabel = ($monthNamesIndoFull[$targetMonth] ?? '') . ' ' . $targetYear;

        } elseif ($filter === 'year') {
            // Group by month for the specific target year
            $rawPoints = Order::whereYear('tanggal_order', $targetYear)
                ->selectRaw('MONTH(tanggal_order) as label_key, 
                             SUM(case when status = "selesai" then total_harga else 0 end) as total_rev, 
                             COUNT(case when status = "selesai" then 1 else null end) as count_comp,
                             COUNT(case when status = "dibatalkan" then 1 else null end) as count_cancel')
                ->groupBy('label_key')
                ->orderBy('label_key')
                ->get();
            
            $weeklyRevenue = [];
            $mapped = [];
            foreach ($rawPoints as $p) {
                $mapped[$p->label_key] = $p;
            }
            
            $monthNames = ['Jan', 'Feb', 'Mar', 'Apr', 'Mei', 'Jun', 'Jul', 'Agu', 'Sep', 'Okt', 'Nov', 'Des'];
            for ($m = 1; $m <= 12; $m++) {
                $label = $monthNames[$m - 1];
                $total = isset($mapped[$m]) ? (double)$mapped[$m]->total_rev : 0.0;
                $count = isset($mapped[$m]) ? (int)$mapped[$m]->count_comp : 0;
                $cancelled = isset($mapped[$m]) ? (int)$mapped[$m]->count_cancel : 0;
                $weeklyRevenue[] = [
                    'date' => $label,
                    'label' => $label,
                    'total' => $total,
                    'count' => $count,
                    'cancelled' => $cancelled,
                ];
            }

            $periodLabel = 'Tahun ' . $targetYear;

        } else {
            // Default: 'week' (last 7 days ending on targetDate)
            $carbonDate = \Carbon\Carbon::parse($targetDate);
            $startDate = $carbonDate->copy()->subDays(6)->format('Y-m-d');
            $endDate = $carbonDate->format('Y-m-d');

            $rawPoints = Order::whereBetween('tanggal_order', [$startDate . ' 00:00:00', $endDate . ' 23:59:59'])
                ->selectRaw('DATE_FORMAT(tanggal_order, "%Y-%m-%d") as label_key, 
                             SUM(case when status = "selesai" then total_harga else 0 end) as total_rev, 
                             COUNT(case when status = "selesai" then 1 else null end) as count_comp,
                             COUNT(case when status = "dibatalkan" then 1 else null end) as count_cancel')
                ->groupBy('label_key')
                ->orderBy('label_key')
                ->get();
            
            $weeklyRevenue = [];
            $mapped = [];
            foreach ($rawPoints as $p) {
                $mapped[$p->label_key] = $p;
            }
            
            $dayNamesIndo = [
                'Sunday' => 'Minggu',
                'Monday' => 'Senin',
                'Tuesday' => 'Selasa',
                'Wednesday' => 'Rabu',
                'Thursday' => 'Kamis',
                'Friday' => 'Jumat',
                'Saturday' => 'Sabtu'
            ];
            
            for ($i = 6; $i >= 0; $i--) {
                $dateObj = $carbonDate->copy()->subDays($i);
                $key = $dateObj->format('Y-m-d');
                $englishDayName = $dateObj->format('l');
                // "pake nama harinya aja" (just the day name, e.g. "Senin")
                $label = $dayNamesIndo[$englishDayName] ?? $englishDayName;
                $total = isset($mapped[$key]) ? (double)$mapped[$key]->total_rev : 0.0;
                $count = isset($mapped[$key]) ? (int)$mapped[$key]->count_comp : 0;
                $cancelled = isset($mapped[$key]) ? (int)$mapped[$key]->count_cancel : 0;
                $weeklyRevenue[] = [
                    'date' => $key,
                    'label' => $label,
                    'total' => $total,
                    'count' => $count,
                    'cancelled' => $cancelled,
                ];
            }

            $carbonStart = \Carbon\Carbon::parse($startDate);
            $carbonEnd = \Carbon\Carbon::parse($endDate);
            $periodLabel = $carbonStart->day . ' ' . ($monthNamesIndoFull[$carbonStart->month] ?? '') . ' - ' . $carbonEnd->day . ' ' . ($monthNamesIndoFull[$carbonEnd->month] ?? '') . ' ' . $carbonEnd->year;
        }

        // Fetch filtered branch revenue points
        if ($filter === 'day') {
            $rawBranchPoints = Order::whereDate('tanggal_order', $targetDate)
                ->selectRaw('branch_id, HOUR(tanggal_order) as label_key, 
                             SUM(case when status = "selesai" then total_harga else 0 end) as total_rev, 
                             COUNT(case when status = "selesai" then 1 else null end) as count_comp,
                             COUNT(case when status = "dibatalkan" then 1 else null end) as count_cancel')
                ->groupBy('branch_id', 'label_key')
                ->get();
        } elseif ($filter === 'month') {
            $rawBranchPoints = Order::whereBetween('tanggal_order', [$startDate . ' 00:00:00', $endDate . ' 23:59:59'])
                ->selectRaw('branch_id, DATE_FORMAT(tanggal_order, "%Y-%m-%d") as label_key, 
                             SUM(case when status = "selesai" then total_harga else 0 end) as total_rev, 
                             COUNT(case when status = "selesai" then 1 else null end) as count_comp,
                             COUNT(case when status = "dibatalkan" then 1 else null end) as count_cancel')
                ->groupBy('branch_id', 'label_key')
                ->get();
        } elseif ($filter === 'year') {
            $rawBranchPoints = Order::whereYear('tanggal_order', $targetYear)
                ->selectRaw('branch_id, MONTH(tanggal_order) as label_key, 
                             SUM(case when status = "selesai" then total_harga else 0 end) as total_rev, 
                             COUNT(case when status = "selesai" then 1 else null end) as count_comp,
                             COUNT(case when status = "dibatalkan" then 1 else null end) as count_cancel')
                ->groupBy('branch_id', 'label_key')
                ->get();
        } else {
            $rawBranchPoints = Order::whereBetween('tanggal_order', [$startDate . ' 00:00:00', $endDate . ' 23:59:59'])
                ->selectRaw('branch_id, DATE_FORMAT(tanggal_order, "%Y-%m-%d") as label_key, 
                             SUM(case when status = "selesai" then total_harga else 0 end) as total_rev, 
                             COUNT(case when status = "selesai" then 1 else null end) as count_comp,
                             COUNT(case when status = "dibatalkan" then 1 else null end) as count_cancel')
                ->groupBy('branch_id', 'label_key')
                ->get();
        }

        // Fetch all active branches and group their data
        $activeBranches = Branch::where('status', 'active')->get();
        $branchRevenues = [];

        // Build mapping structure for branches: [branch_id][label_key]
        $mappedBranch = [];
        foreach ($rawBranchPoints as $p) {
            $mappedBranch[$p->branch_id][$p->label_key] = $p;
        }

        foreach ($activeBranches as $b) {
            $bPoints = [];
            
            if ($filter === 'day') {
                for ($h = 0; $h < 24; $h++) {
                    $label = sprintf("%02d:00", $h);
                    $total = isset($mappedBranch[$b->branch_id][$h]) ? (double)$mappedBranch[$b->branch_id][$h]->total_rev : 0.0;
                    $count = isset($mappedBranch[$b->branch_id][$h]) ? (int)$mappedBranch[$b->branch_id][$h]->count_comp : 0;
                    $cancelled = isset($mappedBranch[$b->branch_id][$h]) ? (int)$mappedBranch[$b->branch_id][$h]->count_cancel : 0;
                    $bPoints[] = [
                        'date' => $label,
                        'label' => $label,
                        'total' => $total,
                        'count' => $count,
                        'cancelled' => $cancelled,
                    ];
                }
            } elseif ($filter === 'month') {
                for ($d = 1; $d <= $daysInMonth; $d++) {
                    $key = sprintf("%04d-%02d-%02d", $targetYear, $targetMonth, $d);
                    $label = sprintf("%02d", $d);
                    $total = isset($mappedBranch[$b->branch_id][$key]) ? (double)$mappedBranch[$b->branch_id][$key]->total_rev : 0.0;
                    $count = isset($mappedBranch[$b->branch_id][$key]) ? (int)$mappedBranch[$b->branch_id][$key]->count_comp : 0;
                    $cancelled = isset($mappedBranch[$b->branch_id][$key]) ? (int)$mappedBranch[$b->branch_id][$key]->count_cancel : 0;
                    $bPoints[] = [
                        'date' => $key,
                        'label' => $label,
                        'total' => $total,
                        'count' => $count,
                        'cancelled' => $cancelled,
                    ];
                }
            } elseif ($filter === 'year') {
                $monthNames = ['Jan', 'Feb', 'Mar', 'Apr', 'Mei', 'Jun', 'Jul', 'Agu', 'Sep', 'Okt', 'Nov', 'Des'];
                for ($m = 1; $m <= 12; $m++) {
                    $label = $monthNames[$m - 1];
                    $total = isset($mappedBranch[$b->branch_id][$m]) ? (double)$mappedBranch[$b->branch_id][$m]->total_rev : 0.0;
                    $count = isset($mappedBranch[$b->branch_id][$m]) ? (int)$mappedBranch[$b->branch_id][$m]->count_comp : 0;
                    $cancelled = isset($mappedBranch[$b->branch_id][$m]) ? (int)$mappedBranch[$b->branch_id][$m]->count_cancel : 0;
                    $bPoints[] = [
                        'date' => $label,
                        'label' => $label,
                        'total' => $total,
                        'count' => $count,
                        'cancelled' => $cancelled,
                    ];
                }
            } else {
                // week
                $carbonDateVal = \Carbon\Carbon::parse($targetDate);
                for ($i = 6; $i >= 0; $i--) {
                    $dateObj = $carbonDateVal->copy()->subDays($i);
                    $key = $dateObj->format('Y-m-d');
                    $englishDayName = $dateObj->format('l');
                    $label = $dayNamesIndoFull[$englishDayName] ?? $englishDayName;
                    $total = isset($mappedBranch[$b->branch_id][$key]) ? (double)$mappedBranch[$b->branch_id][$key]->total_rev : 0.0;
                    $count = isset($mappedBranch[$b->branch_id][$key]) ? (int)$mappedBranch[$b->branch_id][$key]->count_comp : 0;
                    $cancelled = isset($mappedBranch[$b->branch_id][$key]) ? (int)$mappedBranch[$b->branch_id][$key]->count_cancel : 0;
                    $bPoints[] = [
                        'date' => $key,
                        'label' => $label,
                        'total' => $total,
                        'count' => $count,
                        'cancelled' => $cancelled,
                    ];
                }
            }

            $branchRevenues[] = [
                'branch_id' => $b->branch_id,
                'nama_branch' => $b->nama_branch,
                'points' => $bPoints,
            ];
        }

        // Calculate summary for selected period
        $periodRevenue = 0;
        $periodCompleted = 0;
        $periodCancelled = 0;
        foreach ($weeklyRevenue as $p) {
            $periodRevenue += $p['total'];
            $periodCompleted += $p['count'];
            $periodCancelled += $p['cancelled'];
        }

        // Top 5 cabang
        $topBranches = Branch::withCount('orders')
            ->withSum(['orders' => fn($q) => $q->where('status', 'selesai')], 'total_harga')
            ->orderByDesc('orders_count')
            ->limit(5)
            ->get();

        return response()->json([
            'success' => true,
            'data'    => [
                'total_transaksi'      => $totalTransaksi,
                'total_pesanan'        => $totalPesanan,
                'total_cabang'         => $totalCabang,
                'total_pengguna'       => $totalPengguna,
                'total_produk'         => $totalProduk,
                'cabang_aktif'         => $cabangAktif,
                'cabang_pending'       => $cabangPending,
                'pesanan_hari_ini'     => $pesananHariIni,
                'pendapatan_bulan_ini' => $pendapatanBulanIni,
                'weekly_revenue'       => $weeklyRevenue,
                'top_branches'         => $topBranches,
                'period_revenue'       => $periodRevenue,
                'period_completed'     => $periodCompleted,
                'period_cancelled'     => $periodCancelled,
                'period_label'         => $periodLabel,
                'branch_revenues'      => $branchRevenues,
            ],
        ]);
    }

    public function transactions(Request $request)
    {
        $orders = Order::with(['user:id,nama,email', 'branch:branch_id,nama_branch', 'payment'])
            ->when($request->status, fn($q) => $q->where('status', $request->status))
            ->when($request->branch_id, fn($q) => $q->where('branch_id', $request->branch_id))
            ->latest()
            ->paginate(20);

        return response()->json(['success' => true, 'data' => $orders]);
    }

    public function users(Request $request)
    {
        $users = User::when($request->role, fn($q) => $q->where('role', $request->role))
            ->latest()
            ->paginate(20);

        return response()->json(['success' => true, 'data' => $users]);
    }

    public function confirmRefund(Request $request, $id)
    {
        $order = Order::with(['items', 'user', 'branch.user'])->findOrFail($id);

        if ($order->status !== 'butuh_refund') {
            return response()->json(['success' => false, 'message' => 'Pesanan tidak membutuhkan refund'], 400);
        }

        // Eksekusi refund di Midtrans jika ada datanya
        $payment = \App\Models\Payment::where('order_id', $id)->first();
        if ($payment && $payment->transaction_id) {
            try {
                \Midtrans\Config::$serverKey    = config('services.midtrans.server_key');
                \Midtrans\Config::$isProduction = (bool) config('services.midtrans.is_production');
                \Midtrans\Config::$isSanitized  = true;
                \Midtrans\Config::$is3ds        = true;
                \Midtrans\Config::$curlOptions  = [
                    CURLOPT_SSL_VERIFYPEER => false,
                    CURLOPT_SSL_VERIFYHOST => false,
                    CURLOPT_HTTPHEADER     => []
                ];

                $refundParams = [
                    'refund_key' => 'refund-' . $order->order_code . '-' . time(),
                    'amount'     => (int) $payment->jumlah_bayar,
                    'reason'     => 'Refund disetujui oleh admin pusat'
                ];
                \Midtrans\Transaction::refund($payment->transaction_id, $refundParams);
                $payment->update(['status' => 'refund']);
            } catch (\Exception $e) {
                \Illuminate\Support\Facades\Log::error('Admin Midtrans refund error: ' . $e->getMessage());
            }
        }

        // Update status order ke dibatalkan
        $order->update(['status' => 'dibatalkan']);

        // Kembalikan stok produk
        foreach ($order->items as $item) {
            Product::where('product_id', $item->product_id)->increment('stok', $item->qty);
        }

        // Notifikasi ke pembeli
        \App\Helpers\FcmHelper::sendToUser(
            $order->user,
            'Refund Disetujui!',
            "Permintaan refund untuk pesanan #{$order->order_code} telah disetujui. Dana dikembalikan.",
            ['order_id' => $order->order_id, 'type' => 'refund_approved']
        );

        // Notifikasi ke cabang
        if ($order->branch && $order->branch->user) {
            \App\Helpers\FcmHelper::sendToUser(
                $order->branch->user,
                'Pesanan Dibatalkan (Refund)',
                "Pesanan #{$order->order_code} telah dibatalkan karena refund disetujui oleh admin pusat.",
                ['order_id' => $order->order_id, 'type' => 'order_refunded']
            );
        }

        return response()->json(['success' => true, 'message' => 'Refund berhasil dikonfirmasi dan pesanan dibatalkan']);
    }
}
