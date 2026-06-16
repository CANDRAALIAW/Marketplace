<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Model;

class Branch extends Model
{
    protected $table      = 'branch';
    protected $primaryKey = 'branch_id';

    protected $fillable = [
        'user_id', 'nama_branch', 'alamat', 'kota', 'telepon',
        'logo', 'deskripsi', 'rating_avg', 'status', 'destination_id',
    ];

    public function user()
    {
        return $this->belongsTo(User::class, 'user_id');
    }

    public function products()
    {
        return $this->hasMany(Product::class, 'branch_id', 'branch_id');
    }

    public function orders()
    {
        return $this->hasMany(Order::class, 'branch_id', 'branch_id');
    }

    public function shippingDestination()
    {
        return $this->belongsTo(ShippingDestination::class, 'destination_id');
    }
}
