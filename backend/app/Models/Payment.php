<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Model;

class Payment extends Model
{
    protected $table      = 'payment';
    protected $primaryKey = 'payment_id';

    protected $fillable = [
        'order_id', 'metode_pembayaran', 'tanggal_bayar',
        'jumlah_bayar', 'status', 'transaction_id', 'payment_url', 'snap_token',
        'bukti_pembayaran',
    ];

    protected $casts = [
        'jumlah_bayar' => 'decimal:2',
        'tanggal_bayar' => 'datetime',
    ];

    public function order()
    {
        return $this->belongsTo(Order::class, 'order_id', 'order_id');
    }
}
