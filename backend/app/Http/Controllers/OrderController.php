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

        $createdOrders = [];

        $ongkirMap = [
            'J&T Express' => 10000,
            'JNE Reguler' => 12000,
            'SiCepat Reguler' => 9000,
            'POS Indonesia' => 11000,
            'GoSend Instant' => 22000,
        ];
        $ongkir = $ongkirMap[$request->jasa_pengiriman] ?? 10000;

        DB::transaction(function () use ($items, $user, $request, $ongkir, &$createdOrders) {
            $grouped = $items->groupBy('branch_id');

            foreach ($grouped as $branchId => $branchItems) {
                $total = $branchItems->sum('subtotal');

                $order = Order::create([
                    'user_id'           => $user->id,
                    'branch_id'         => $branchId,
                    'order_code'        => 'EP-' . strtoupper(Str::random(8)),
                    'total_harga'       => $total,
                    'ongkir'            => $ongkir,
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
        $request->validate(['status' => 'required|in:diproses,dikirim,selesai,dibatalkan']);

        $branch = $request->user()->branch;
        $order  = Order::where('order_id', $id)->where('branch_id', $branch->branch_id)->firstOrFail();

        $order->update(['status' => $request->status]);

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
        $order = Order::where('order_id', $id)->where('user_id', $request->user()->id)->firstOrFail();

        if (!in_array($order->status, ['pending', 'dibayar'])) {
            return response()->json(['success' => false, 'message' => 'Pesanan tidak dapat dibatalkan'], 400);
        }

        // Jika statusnya pending (belum bayar), langsung batalkan pesanan & cancel di Midtrans
        if ($order->status === 'pending') {
            $payment = Payment::where('order_id', $id)->first();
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
                    
                    \Midtrans\Transaction::cancel($payment->transaction_id);
                    $payment->update(['status' => 'gagal']);
                } catch (\Exception $e) {
                    \Illuminate\Support\Facades\Log::error('Midtrans cancel error on order ' . $id . ': ' . $e->getMessage());
                }
            }

            $order->update(['status' => 'dibatalkan']);

            // Kembalikan stok
            foreach ($order->items as $item) {
                Product::where('product_id', $item->product_id)->increment('stok', $item->qty);
            }

            return response()->json(['success' => true, 'message' => 'Pesanan berhasil dibatalkan']);
        }

        // Jika statusnya sudah dibayar, ajukan refund ke admin pusat (tidak langsung dibatalkan/refund otomatis)
        if ($order->status === 'dibayar') {
            $order->update(['status' => 'butuh_refund']);

            // Notifikasi ke Admin Pusat
            $admin = \App\Models\User::where('role', 'admin')->first();
            if ($admin) {
                \App\Helpers\FcmHelper::sendToUser(
                    $admin,
                    'Permintaan Refund!',
                    "Pelanggan meminta refund untuk pesanan #{$order->order_code}",
                    ['order_id' => $order->order_id, 'type' => 'refund_request']
                );
            }

            return response()->json(['success' => true, 'message' => 'Permintaan refund diajukan. Menunggu persetujuan admin pusat.']);
        }

        return response()->json(['success' => false, 'message' => 'Gagal memproses pembatalan'], 400);
    }
}
