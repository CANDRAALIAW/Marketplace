<?php

namespace App\Http\Controllers;

use App\Models\Order;
use App\Models\Payment;
use Illuminate\Http\Request;
use Midtrans\Config as MidtransConfig;
use Midtrans\Snap as MidtransSnap;

class PaymentController extends Controller
{
    // Inisiasi pembayaran - return payment data dengan snap_token placeholder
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

        // Cek apakah sudah ada payment
        $payment = Payment::where('order_id', $order->order_id)->first();

        if (!$payment) {
            $payment = Payment::create([
                'order_id'            => $order->order_id,
                'jumlah_bayar'        => $order->total_harga + $order->ongkir,
                'status'              => 'pending',
                'metode_pembayaran'   => 'midtrans',
            ]);
        }

        // Metode pembayaran yang dipilih user (opsional)
        $paymentMethod = $request->input('payment_method', null);
        if ($paymentMethod) {
            $payment->update(['metode_pembayaran' => $paymentMethod]);
        } else {
            $storedMethod = $payment->metode_pembayaran;
            if ($storedMethod && $storedMethod !== 'midtrans') {
                $paymentMethod = $storedMethod;
            }
        }

        // Integrasi Midtrans
        if (config('services.midtrans.server_key')) {
            try {
                $this->getMidtransSnapToken($order, $payment, $paymentMethod);
                $payment->refresh();
            } catch (\Exception $e) {
                \Illuminate\Support\Facades\Log::error('Midtrans Snap Error: ' . $e->getMessage());
            }
        }

        // Untuk sekarang return data order untuk UI payment button
        return response()->json([
            'success' => true,
            'message' => 'Silakan lanjutkan pembayaran',
            'data'    => [
                'payment_id'     => $payment->payment_id,
                'order_code'     => $order->order_code,
                'jumlah_bayar'   => $payment->jumlah_bayar,
                'status'         => $payment->status,
                // snap_token akan diisi saat Midtrans aktif
                'snap_token'     => $payment->snap_token,
                'payment_url'     => $payment->payment_url,
                'payment_methods' => [
                    ['id' => 'bca_va', 'name' => 'Transfer BCA'],
                    ['id' => 'bni_va', 'name' => 'Transfer BNI'],
                    ['id' => 'bri_va', 'name' => 'Transfer BRI'],
                    ['id' => 'mandiri_va', 'name' => 'Transfer Mandiri'],
                    ['id' => 'gopay', 'name' => 'GoPay'],
                    ['id' => 'credit_card', 'name' => 'Kartu Kredit'],
                ],
            ],
        ]);
    }

    // Simulasi konfirmasi pembayaran (akan digantikan webhook Midtrans)
    public function confirm(Request $request)
    {
        $request->validate([
            'payment_id' => 'required|integer',
            'metode'     => 'required|string',
        ]);

        $payment = Payment::with(['order.user', 'order.branch.user'])->findOrFail($request->payment_id);
        $order   = $payment->order;

        if ($order->user_id !== $request->user()->id) {
            return response()->json(['success' => false, 'message' => 'Tidak diizinkan'], 403);
        }

        if ($order->status !== 'dibayar') {
            $payment->update([
                'metode_pembayaran' => $request->metode,
                'status'            => 'berhasil',
                'tanggal_bayar'     => now(),
            ]);

            $order->update(['status' => 'dibayar']);

            $this->sendSuccessNotifications($order, $payment);
        }

        return response()->json([
            'success' => true,
            'message' => 'Pembayaran berhasil',
            'data'    => $payment,
        ]);
    }

    // Sinkronisasi status pembayaran dari Midtrans API (dipanggil dari app setelah WebView selesai)
    public function syncStatus(Request $request, $orderId)
    {
        $user    = $request->user();
        $order   = Order::with(['user', 'branch.user'])->where('order_id', $orderId)->where('user_id', $user->id)->firstOrFail();
        $payment = Payment::where('order_id', $orderId)->first();

        if (!$payment || !$payment->transaction_id) {
            return response()->json(['success' => false, 'message' => 'Data pembayaran tidak ditemukan'], 404);
        }

        $this->configureMidtrans();

        try {
            $status = \Midtrans\Transaction::status($payment->transaction_id);

            $transactionStatus = $status->transaction_status ?? null;
            $fraudStatus       = $status->fraud_status ?? null;
            $paymentType       = $status->payment_type ?? null;

            if ($transactionStatus === 'capture' && $fraudStatus === 'accept') {
                if ($order->status !== 'dibayar') {
                    $payment->update(['status' => 'berhasil', 'tanggal_bayar' => now(), 'metode_pembayaran' => $paymentType ?? $payment->metode_pembayaran]);
                    $order->update(['status' => 'dibayar']);
                    $this->sendSuccessNotifications($order, $payment);
                }
            } elseif ($transactionStatus === 'settlement') {
                if ($order->status !== 'dibayar') {
                    $payment->update(['status' => 'berhasil', 'tanggal_bayar' => now(), 'metode_pembayaran' => $paymentType ?? $payment->metode_pembayaran]);
                    $order->update(['status' => 'dibayar']);
                    $this->sendSuccessNotifications($order, $payment);
                }
            } elseif (in_array($transactionStatus, ['cancel', 'deny', 'expire'])) {
                $payment->update(['status' => 'gagal']);
                $order->update(['status' => 'dibatalkan']);
            } elseif ($transactionStatus === 'refund') {
                $payment->update(['status' => 'refund']);
                $order->update(['status' => 'dibatalkan']);
            }

            $payment->refresh();
            $order->refresh();

            return response()->json([
                'success' => true,
                'data'    => [
                    'transaction_status' => $transactionStatus,
                    'order_status'       => $order->status,
                    'payment_status'     => $payment->status,
                ],
            ]);
        } catch (\Exception $e) {
            \Illuminate\Support\Facades\Log::error('Midtrans syncStatus Error: ' . $e->getMessage());
            return response()->json(['success' => false, 'message' => 'Gagal cek status: ' . $e->getMessage()], 500);
        }
    }

    // Webhook Midtrans (dipanggil otomatis oleh Midtrans)
    public function callback(Request $request)
    {
        $orderId       = $request->order_id;
        $statusCode    = $request->status_code;
        $grossAmount   = $request->gross_amount;
        $signatureKey  = $request->signature_key;

        // Verifikasi signature
        $serverKey = config('services.midtrans.server_key');
        $hash      = hash('sha512', $orderId . $statusCode . $grossAmount . $serverKey);

        if ($hash !== $signatureKey) {
            return response()->json(['message' => 'Invalid signature'], 403);
        }

        $payment = Payment::with(['order.user', 'order.branch.user'])->where('transaction_id', $orderId)->orWhereHas('order', function ($q) use ($orderId) {
            $q->where('order_code', $orderId);
        })->first();

        if (!$payment) {
            return response()->json(['message' => 'Payment not found'], 404);
        }

        $transactionStatus = $request->transaction_status;
        $fraudStatus       = $request->fraud_status;

        if ($transactionStatus === 'capture' && $fraudStatus === 'accept') {
            if ($payment->order->status !== 'dibayar') {
                $payment->update(['status' => 'berhasil', 'tanggal_bayar' => now()]);
                $payment->order->update(['status' => 'dibayar']);
                $this->sendSuccessNotifications($payment->order, $payment);
            }
        } elseif ($transactionStatus === 'settlement') {
            if ($payment->order->status !== 'dibayar') {
                $payment->update(['status' => 'berhasil', 'tanggal_bayar' => now()]);
                $payment->order->update(['status' => 'dibayar']);
                $this->sendSuccessNotifications($payment->order, $payment);
            }
        } elseif (in_array($transactionStatus, ['cancel', 'deny', 'expire'])) {
            $payment->update(['status' => 'gagal']);
            $payment->order->update(['status' => 'dibatalkan']);
        } elseif ($transactionStatus === 'refund') {
            $payment->update(['status' => 'refund']);
            $payment->order->update(['status' => 'dibatalkan']);
        }

        return response()->json(['message' => 'OK']);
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

    protected function configureMidtrans()
    {
        MidtransConfig::$serverKey    = config('services.midtrans.server_key');
        MidtransConfig::$isProduction = (bool) config('services.midtrans.is_production');
        MidtransConfig::$isSanitized  = true;
        MidtransConfig::$is3ds        = true;
        MidtransConfig::$curlOptions  = [
            CURLOPT_SSL_VERIFYPEER => false,
            CURLOPT_SSL_VERIFYHOST => false,
            CURLOPT_HTTPHEADER     => []
        ];
    }

    protected function getMidtransSnapToken($order, $payment, $paymentMethod = null)
    {
        $this->configureMidtrans();

        $transactionId = $order->order_code . '-' . time();

        $params = [
            'transaction_details' => [
                'order_id' => $transactionId,
                'gross_amount' => (int) $payment->jumlah_bayar,
            ],
            'customer_details' => [
                'first_name' => $order->user->nama ?? 'Customer',
                'email' => $order->user->email ?? 'customer@mail.com',
                'phone' => $order->user->no_hp ?? '',
            ],
        ];

        // Batasi metode pembayaran sesuai pilihan user
        if ($paymentMethod) {
            $methodMap = [
                'bca_va'      => ['bca_va'],
                'bni_va'      => ['bni_va'],
                'bri_va'      => ['bri_va'],
                'mandiri_va'  => ['echannel'],
                'gopay'       => ['gopay'],
                'credit_card' => ['credit_card'],
            ];
            $enabled = $methodMap[$paymentMethod] ?? null;
            if ($enabled) {
                $params['enabled_payments'] = $enabled;
            }
        }

        $snapToken = MidtransSnap::getSnapToken($params);

        $payment->update([
            'snap_token' => $snapToken,
            'payment_url' => 'https://app.sandbox.midtrans.com/snap/v2/vtweb/' . $snapToken,
            'transaction_id' => $transactionId,
        ]);

        return $snapToken;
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
