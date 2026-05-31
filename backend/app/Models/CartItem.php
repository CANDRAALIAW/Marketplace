<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Model;

class CartItem extends Model
{
    protected $table      = 'cart_item';
    protected $primaryKey = 'cart_item_id';
    protected $fillable   = ['cart_id', 'product_id', 'branch_id', 'qty', 'subtotal'];

    protected $casts = ['subtotal' => 'decimal:2'];

    public function cart()
    {
        return $this->belongsTo(Cart::class, 'cart_id', 'cart_id');
    }

    public function product()
    {
        return $this->belongsTo(Product::class, 'product_id', 'product_id');
    }

    public function branch()
    {
        return $this->belongsTo(Branch::class, 'branch_id', 'branch_id');
    }
}
