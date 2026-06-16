<?php

namespace App\Http\Controllers;

use App\Models\Order;
use App\Models\OrderItem;
use App\Models\Payment;
use App\Models\Cart;
use App\Models\CartItem;
use App\Models\Product;
use App\Helpers\FcmHelper;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Str;

class OrderController extends Controller
{
    // Checkout multi-cabang: 1 request → N orders per cabang
    public function checkout(Request $request)
    {
        $request->validate([
            'alamat_pengiriman' => 'required|string',
            'catatan'           => 'nullable|string',
            'jasa_pengiriman'   => 'required|string',
            'branch_ids'        => 'nullable|array', // checkout item dari cabang tertentu saja
            // Catatan: ongkir TIDAK diterima dari client, selalu dihitung server-side
        ]);

        $user = $request->user();
        $cart = Cart::where('user_id', $user->id)->first();

        if (!$cart) {
            return response()->json(['success' => false, 'message' => 'Keranjang kosong'], 400);
        }

        $query = CartItem::where('cart_id', $cart->cart_id)
            ->with('product');

        if (!empty($request->branch_ids)) {
            $query->whereIn('branch_id', $request->branch_ids);
        }

        $items = $query->get();

        if ($items->isEmpty()) {
            return response()->json(['success' => false, 'message' => 'Tidak ada item untuk di-checkout'], 400);
        }

        // Validasi stok sebelum checkout (cegah overselling)
        foreach ($items as $item) {
            if (!$item->product || !$item->product->is_active) {
                return response()->json([
                    'success' => false,
                    'message' => "Produk '{$item->product->nama_product}' sudah tidak tersedia"
                ], 400);
            }
            if ($item->qty > $item->product->stok) {
                return response()->json([
                    'success' => false,
                    'message' => "Stok '{$item->product->nama_product}' tidak mencukupi (tersisa {$item->product->stok})"
                ], 400);
            }
        }

        $createdOrders = [];
        $komerceService = new \App\Services\KomerceService();

        DB::transaction(function () use ($items, $user, $request, $komerceService, &$createdOrders) {
            $grouped = $items->groupBy('branch_id');

            foreach ($grouped as $branchId => $branchItems) {
                $total = $branchItems->sum('subtotal');
                $branch = \App\Models\Branch::find($branchId);

                // Hitung total berat dalam gram untuk cabang ini
                $totalWeight = 0;
                foreach ($branchItems as $item) {
                    $totalWeight += ($item->product->berat ?? 100) * $item->qty;
                }

                // Ekstrak nama kurir dari jasa_pengiriman (misal: "JNE Standard" -> "jne")
                $courierParts = explode(' ', $request->jasa_pengiriman);
                $courierName = $courierParts[0] ?? 'JNE';

                $courierCode = 'jne';
                switch (strtolower($courierName)) {
                    case 'sicepat':
                        $courierCode = 'sicepat';
                        break;
                    case 'j&t':
                        $courierCode = 'jnt';
                        break;
                    case 'pos':
                        $courierCode = 'pos';
                        break;
                    default:
                        $courierCode = strtolower($courierName);
                        break;
                }

                // Hitung ongkir dari server menggunakan KomerceService
                // TIDAK menggunakan input dari client agar tidak bisa dimanipulasi
                $branchOngkir = 10000; // Fallback default

                if ($user->destination_id && $branch && $branch->destination_id) {
                    // Komerce API v1 mengembalikan flat array:
                    // [ { service, description, cost, etd }, ... ]
                    $costs = $komerceService->calculateCost(
                        $branch->destination_id,
                        $user->destination_id,
                        $totalWeight,
                        $courierCode
                    );

                    if (is_array($costs) && !empty($costs)) {
                        // Coba cocokkan service code dari nama jasa (misal: "JNE REG" → "REG")
                        $serviceCode = isset($courierParts[1]) ? strtoupper($courierParts[1]) : '';

                        $matchedCost = null;
                        foreach ($costs as $costItem) {
                            if ($serviceCode && strtoupper($costItem['service'] ?? '') === $serviceCode) {
                                $matchedCost = $costItem['cost'] ?? null;
                                break;
                            }
                        }

                        // Jika tidak ada yang cocok, ambil yang pertama
                        if ($matchedCost === null && !empty($costs[0])) {
                            $matchedCost = $costs[0]['cost'] ?? null;
                        }

                        if ($matchedCost !== null) {
                            $branchOngkir = (double) $matchedCost;
                        }
                    }
                }

                $order = Order::create([
                    'user_id'           => $user->id,
                    'branch_id'         => $branchId,
                    'order_code'        => 'EP-' . strtoupper(Str::random(8)),
                    'total_harga'       => $total,
                    'ongkir'            => $branchOngkir,
                    'jasa_pengiriman'   => $request->jasa_pengiriman,
                    'status'            => 'pending',
                    'alamat_pengiriman' => $request->alamat_pengiriman,
                    'catatan'           => $request->catatan,
                    'tanggal_order'     => now(),
                ]);

                foreach ($branchItems as $item) {
                    OrderItem::create([
                        'order_id'     => $order->order_id,
                        'product_id'   => $item->product_id,
                        'qty'          => $item->qty,
                        'harga_satuan' => $item->product->harga,
                        'subtotal'     => $item->subtotal,
                    ]);

                    // Kurangi stok
                    Product::where('product_id', $item->product_id)
                        ->decrement('stok', $item->qty);
                }

                // Hapus cart items yang di-checkout
                CartItem::whereIn('cart_item_id', $branchItems->pluck('cart_item_id'))->delete();

                // Notifikasi ke cabang
                FcmHelper::sendToUser(
                    $order->branch->user,
                    'Pesanan Baru!',
                    "Anda mendapat pesanan baru #{$order->order_code}",
                    ['order_id' => $order->order_id, 'type' => 'order_new']
                );

                $createdOrders[] = $order->load(['items.product', 'branch']);
            }
        });

        return response()->json([
            'success' => true,
            'message' => 'Checkout berhasil',
            'data'    => $createdOrders,
        ], 201);
    }

    public function index(Request $request)
    {
        $user   = $request->user();
        $query  = Order::with([
            'branch:branch_id,user_id,nama_branch,logo',
            'user:id,nama,no_hp',
            'items.product:product_id,nama_product,gambar',
            'payment'
        ]);

        if ($user->role === 'customer') {
            $query->where('user_id', $user->id);
        } elseif ($user->role === 'branch') {
            $query->where('branch_id', $user->branch->branch_id);
        }

        if ($request->status) {
            $query->where('status', $request->status);
        }

        $orders = $query->latest()->paginate(15);

        return response()->json(['success' => true, 'data' => $orders]);
    }

    public function show(Request $request, $id)
    {
        $user  = $request->user();
        $order = Order::with([
            'branch:branch_id,user_id,nama_branch,kota,telepon,logo',
            'user:id,nama,no_hp,alamat',
            'items.product:product_id,nama_product,gambar,harga',
            'payment',
        ])->findOrFail($id);

        // Authorization
        if ($user->role === 'customer' && $order->user_id !== $user->id) {
            return response()->json(['success' => false, 'message' => 'Tidak diizinkan'], 403);
        }
        if ($user->role === 'branch' && $order->branch_id !== $user->branch->branch_id) {
            return response()->json(['success' => false, 'message' => 'Tidak diizinkan'], 403);
        }

        return response()->json(['success' => true, 'data' => $order]);
    }

    public function updateStatus(Request $request, $id)
    {
        $request->validate(['status' => 'required|in:diproses,dikirim,selesai']);

        $branch = $request->user()->branch;
        $order  = Order::with('items')->where('order_id', $id)->where('branch_id', $branch->branch_id)->firstOrFail();

        $order->update(['status' => $request->status]);

        // Jika pesanan selesai, update counter terjual untuk setiap produk
        if ($request->status === 'selesai') {
            foreach ($order->items as $item) {
                Product::where('product_id', $item->product_id)
                    ->increment('terjual', $item->qty);
            }
        }

        // Notifikasi ke pembeli
        $statusLabel = [
            'diproses'   => 'sedang diproses',
            'dikirim'    => 'sedang dikirim',
            'selesai'    => 'telah selesai',
            'dibatalkan' => 'dibatalkan',
        ];

        FcmHelper::sendToUser(
            $order->user,
            'Update Pesanan',
            "Pesanan #{$order->order_code} {$statusLabel[$request->status]}",
            ['order_id' => $order->order_id, 'type' => 'order_status', 'status' => $request->status]
        );

        return response()->json(['success' => true, 'message' => 'Status pesanan diperbarui', 'data' => $order]);
    }

    public function cancel(Request $request, $id)
    {
        $order = Order::with('items')->where('order_id', $id)->where('user_id', $request->user()->id)->firstOrFail();

        // Hanya pesanan berstatus 'pending' yang bisa dibatalkan
        if ($order->status !== 'pending') {
            return response()->json([
                'success' => false,
                'message' => 'Pesanan yang sudah dibayar atau sedang diproses tidak dapat dibatalkan.'
            ], 400);
        }

        // Update status pembayaran jika ada
        $payment = Payment::where('order_id', $id)->first();
        if ($payment) {
            $payment->update(['status' => 'gagal']);
        }

        $order->update(['status' => 'dibatalkan']);

        // Kembalikan stok
        foreach ($order->items as $item) {
            Product::where('product_id', $item->product_id)->increment('stok', $item->qty);
        }

        return response()->json(['success' => true, 'message' => 'Pesanan berhasil dibatalkan']);
    }

    public function complete(Request $request, $id)
    {
        $order = Order::with('items')->where('order_id', $id)->where('user_id', $request->user()->id)->firstOrFail();

        // Hanya pesanan berstatus 'dikirim' yang bisa diselesaikan oleh pembeli
        if ($order->status !== 'dikirim') {
            return response()->json([
                'success' => false,
                'message' => 'Pesanan hanya dapat diselesaikan jika statusnya sedang dikirim.'
            ], 400);
        }

        $order->update(['status' => 'selesai']);

        // Update counter terjual untuk setiap produk
        foreach ($order->items as $item) {
            Product::where('product_id', $item->product_id)
                ->increment('terjual', $item->qty);
        }

        // Notifikasi ke cabang
        if ($order->branch && $order->branch->user) {
            FcmHelper::sendToUser(
                $order->branch->user,
                'Pesanan Selesai!',
                "Pesanan #{$order->order_code} telah diterima oleh pembeli.",
                ['order_id' => $order->order_id, 'type' => 'order_completed']
            );
        }

        return response()->json(['success' => true, 'message' => 'Pesanan berhasil diselesaikan']);
    }
}
