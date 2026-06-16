<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Model;

class ShippingDestination extends Model
{
    protected $table = 'shipping_destinations';
    public $incrementing = false; // Komerce ID is primary key
    protected $keyType = 'int';

    protected $fillable = [
        'id', 'label', 'province_name', 'city_name', 'district_name', 'subdistrict_name', 'postal_code'
    ];
}
