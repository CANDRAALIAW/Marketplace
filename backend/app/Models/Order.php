<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Model;

class Order extends Model
{
    protected $table      = 'orders';
    protected $primaryKey = 'order_id';

    protected $fillable = [
        'user_id', 'branch_id', 'order_code', 'tanggal_order',
        'total_harga', 'ongkir', 'jasa_pengiriman', 'status', 'alamat_pengiriman', 'catatan',
    ];

    protected $casts = [
        'total_harga'    => 'decimal:2',
        'ongkir'         => 'decimal:2',
        'tanggal_order'  => 'datetime',
    ];

    public function user()
    {
        return $this->belongsTo(User::class, 'user_id');
    }

    public function branch()
    {
        return $this->belongsTo(Branch::class, 'branch_id', 'branch_id');
    }

    public function items()
    {
        return $this->hasMany(OrderItem::class, 'order_id', 'order_id');
    }

    public function payment()
    {
        return $this->hasOne(Payment::class, 'order_id', 'order_id');
    }
}
