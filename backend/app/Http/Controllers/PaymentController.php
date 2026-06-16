<?php

namespace App\Http\Controllers;

use App\Models\Order;
use App\Models\Payment;
use Illuminate\Http\Request;


class PaymentController extends Controller
{
    // Inisiasi pembayaran - return payment data
    public function create(Request $request)
    {
        $request->validate(['order_id' => 'required|integer']);

        $user  = $request->user();
        $order = Order::with('items.product')->where('order_id', $request->order_id)
            ->where('user_id', $user->id)
            ->firstOrFail();

        if ($order->status !== 'pending') {
            return response()->json(['success' => false, 'message' => 'Status pesanan tidak valid'], 400);
        }

        // Metode pembayaran: default ke 'barcode'
        $paymentMethod = $request->input('payment_method', 'barcode');

        // Cek apakah sudah ada payment
        $payment = Payment::where('order_id', $order->order_id)->first();

        $qrisString = null;
        $paymentUrl = null;

        // Panggil Qrisly API untuk membuat QRIS dinamis
        $apiKey = config('services.qrisly.api_key', 'Px5bTWKK939162d28bc06968HMdntMG5');
        $qrisId = (int) config('services.qrisly.qris_id', 241);
        $amount = (int) round($order->total_harga + $order->ongkir);

        try {
            $response = \Illuminate\Support\Facades\Http::withoutVerifying()->withHeaders([
                'X-API-Key' => $apiKey,
                'Content-Type' => 'application/json'
            ])->post('https://api-sandbox.collaborator.komerce.id/user/api/v1/qrisly/generate-qris', [
                'qris_id' => $qrisId,
                'output_type' => 'image',
                'amount' => $amount,
                'order_id' => $order->order_code
            ]);

            if ($response->successful()) {
                $resData = $response->json()['data'] ?? [];
                $qrisString = $resData['qris_string'] ?? null;
                if ($qrisString) {
                    $paymentUrl = "https://api.qrserver.com/v1/create-qr-code/?size=600x600&data=" . urlencode($qrisString);
                }
            } else {
                \Illuminate\Support\Facades\Log::error("Qrisly generate-qris failed: " . $response->body());
            }
        } catch (\Exception $e) {
            \Illuminate\Support\Facades\Log::error("Qrisly generate-qris error: " . $e->getMessage());
        }

        if (!$payment) {
            $payment = Payment::create([
                'order_id'            => $order->order_id,
                'jumlah_bayar'        => $order->total_harga + $order->ongkir,
                'status'              => 'pending',
                'metode_pembayaran'   => $paymentMethod,
                'payment_url'         => $paymentUrl,
                'snap_token'          => $qrisString,
            ]);
        } else {
            $payment->update([
                'metode_pembayaran' => $paymentMethod,
                'payment_url'       => $paymentUrl,
                'snap_token'        => $qrisString,
            ]);
        }

        return response()->json([
            'success' => true,
            'message' => 'Silakan lanjutkan pembayaran',
            'data'    => [
                'payment_id'      => $payment->payment_id,
                'order_code'      => $order->order_code,
                'jumlah_bayar'    => $payment->jumlah_bayar,
                'status'          => $payment->status,
                'snap_token'      => $payment->snap_token,
                'payment_url'     => $payment->payment_url,
                'payment_methods' => [
                    ['id' => 'barcode', 'name' => 'QRIS Barcode'],
                ],
            ],
        ]);
    }


    // Konfirmasi pembayaran qris / barcode secara manual dari client dengan bukti foto
    public function confirm(Request $request)
    {
        $request->validate([
            'payment_id'       => 'required|integer',
            'metode'           => 'required|string',
            'bukti_pembayaran' => 'required|image|mimes:jpeg,png,jpg|max:2048', // Maksimal 2MB
        ]);

        $payment = Payment::with(['order.user', 'order.branch.user'])->findOrFail($request->payment_id);
        $order   = $payment->order;

        if ($order->user_id !== $request->user()->id) {
            return response()->json(['success' => false, 'message' => 'Tidak diizinkan'], 403);
        }

        $buktiPath = null;
        if ($request->hasFile('bukti_pembayaran')) {
            $file = $request->file('bukti_pembayaran');
            $filename = time() . '_' . uniqid() . '.' . $file->getClientOriginalExtension();
            $uploadDir = public_path('uploads/bukti_pembayaran');
            if (!file_exists($uploadDir)) {
                mkdir($uploadDir, 0755, true);
            }
            $file->move($uploadDir, $filename);
            $buktiPath = 'uploads/bukti_pembayaran/' . $filename;
        }

        if ($order->status !== 'dibayar') {
            $payment->update([
                'metode_pembayaran' => $request->metode,
                'status'            => 'berhasil',
                'tanggal_bayar'     => now(),
                'bukti_pembayaran'  => $buktiPath,
            ]);

            $order->update(['status' => 'dibayar']);

            $this->sendSuccessNotifications($order, $payment);
        }

        return response()->json([
            'success' => true,
            'message' => 'Pembayaran berhasil dikonfirmasi',
            'data'    => $payment,
        ]);
    }



    public function status(Request $request, $orderId)
    {
        $order   = Order::where('order_id', $orderId)->where('user_id', $request->user()->id)->firstOrFail();
        $payment = Payment::where('order_id', $orderId)->first();

        return response()->json([
            'success' => true,
            'data'    => [
                'order_status'   => $order->status,
                'payment_status' => $payment?->status ?? 'belum_bayar',
                'payment'        => $payment,
            ],
        ]);
    }

    public function qrislyWebhook(Request $request)
    {
        \Illuminate\Support\Facades\Log::info("Qrisly Webhook received: " . json_encode($request->all()));

        $orderCode = $request->input('order_id') ?? $request->input('external_id') ?? $request->input('reference_id');
        $status = strtolower($request->input('status') ?? $request->input('payment_status') ?? '');

        if (!$orderCode) {
            return response()->json(['success' => false, 'message' => 'Invalid order code'], 400);
        }

        // Cari order berdasarkan order_code
        $order = Order::with(['user', 'branch.user'])->where('order_code', $orderCode)->first();
        if (!$order) {
            return response()->json(['success' => false, 'message' => 'Order not found'], 404);
        }

        // Jika status callback menandakan sukses pembayaran
        if (in_array($status, ['success', 'paid', 'settlement', 'berhasil'])) {
            $payment = Payment::where('order_id', $order->order_id)->first();
            if ($payment && $order->status !== 'dibayar') {
                $payment->update([
                    'status' => 'berhasil',
                    'tanggal_bayar' => now(),
                ]);

                $order->update(['status' => 'dibayar']);

                $this->sendSuccessNotifications($order, $payment);
            }
        }

        return response()->json(['success' => true, 'message' => 'Webhook processed successfully']);
    }

    public function simulatePaymentSuccess($orderCode)
    {
        $order = Order::with(['user', 'branch.user'])->where('order_code', $orderCode)->first();
        if (!$order) {
            return response()->json(['success' => false, 'message' => 'Pesanan tidak ditemukan'], 404);
        }

        $payment = Payment::where('order_id', $order->order_id)->first();
        if ($payment && $order->status !== 'dibayar') {
            $payment->update([
                'status' => 'berhasil',
                'tanggal_bayar' => now(),
            ]);

            $order->update(['status' => 'dibayar']);

            $this->sendSuccessNotifications($order, $payment);
        }

        return response()->json([
            'success' => true,
            'message' => "Simulasi pembayaran sukses untuk pesanan #{$orderCode} berhasil dijalankan!",
            'data' => [
                'order_code' => $orderCode,
                'order_status' => $order->status,
                'payment_status' => $payment?->status
            ]
        ]);
    }



    private function sendSuccessNotifications($order, $payment)
    {
        // 1. Notifikasi ke Pembeli
        \App\Helpers\FcmHelper::sendToUser(
            $order->user,
            'Pembayaran Berhasil!',
            "Pembayaran Anda untuk pesanan #{$order->order_code} telah diterima. Pesanan akan segera diproses.",
            ['order_id' => $order->order_id, 'type' => 'payment_success']
        );

        // 2. Notifikasi ke Cabang
        if ($order->branch && $order->branch->user) {
            \App\Helpers\FcmHelper::sendToUser(
                $order->branch->user,
                'Pembayaran Diterima!',
                "Pesanan #{$order->order_code} telah dibayar. Silakan proses pesanan.",
                ['order_id' => $order->order_id, 'type' => 'payment_received']
            );
        }

        // 3. Notifikasi ke Admin Pusat
        $admin = \App\Models\User::where('role', 'admin')->first();
        if ($admin) {
            \App\Helpers\FcmHelper::sendToUser(
                $admin,
                'Transaksi Baru!',
                "Pembayaran berhasil diterima untuk pesanan #{$order->order_code} senilai Rp " . number_format($payment->jumlah_bayar, 0, ',', '.'),
                ['order_id' => $order->order_id, 'type' => 'admin_payment_received']
            );
        }
    }
}
