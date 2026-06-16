<?php

namespace App\Models;

use Illuminate\Foundation\Auth\User as Authenticatable;
use Illuminate\Notifications\Notifiable;
use Laravel\Sanctum\HasApiTokens;

class User extends Authenticatable
{
    use HasApiTokens, Notifiable;

    protected $fillable = [
        'nama', 'email', 'password', 'no_hp', 'alamat', 'latitude', 'longitude', 'role', 'avatar', 'fcm_token', 'destination_id',
        'jenis_kelamin', 'tanggal_lahir', 'no_hp_alternatif', 'catatan_pengiriman',
        'nama_jalan', 'no_rumah', 'rt_rw', 'kelurahan', 'kecamatan', 'kota', 'provinsi', 'kode_pos',
    ];

    protected $hidden = ['password', 'remember_token'];

    protected $casts = [
        'email_verified_at' => 'datetime',
    ];

    public function branch()
    {
        return $this->hasOne(Branch::class, 'user_id');
    }

    public function cart()
    {
        return $this->hasOne(Cart::class, 'user_id');
    }

    public function orders()
    {
        return $this->hasMany(Order::class, 'user_id');
    }

    public function wishlist()
    {
        return $this->hasOne(Wishlist::class, 'user_id');
    }

    public function reviews()
    {
        return $this->hasMany(Review::class, 'user_id');
    }

    public function notifications()
    {
        return $this->hasMany(Notification::class, 'user_id');
    }

    public function shippingDestination()
    {
        return $this->belongsTo(ShippingDestination::class, 'destination_id');
    }
}
