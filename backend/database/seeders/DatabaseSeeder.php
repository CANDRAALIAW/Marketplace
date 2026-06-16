<?php

namespace Database\Seeders;

use Illuminate\Database\Seeder;
use Illuminate\Support\Facades\Hash;
use Illuminate\Support\Facades\DB;

class DatabaseSeeder extends Seeder
{
    public function run(): void
    {
        // Shipping Destinations
        DB::table('shipping_destinations')->insert([
            [
                'id' => 2273,
                'label' => 'Cilandak, Jakarta Selatan, DKI Jakarta',
                'province_name' => 'DKI Jakarta',
                'city_name' => 'Jakarta Selatan',
                'district_name' => 'Cilandak',
                'subdistrict_name' => 'Cilandak Barat',
                'postal_code' => '12430',
                'created_at' => now(),
                'updated_at' => now(),
            ],
            [
                'id' => 1234,
                'label' => 'Coblong, Bandung, Jawa Barat',
                'province_name' => 'Jawa Barat',
                'city_name' => 'Bandung',
                'district_name' => 'Coblong',
                'subdistrict_name' => 'Dago',
                'postal_code' => '40135',
                'created_at' => now(),
                'updated_at' => now(),
            ]
        ]);

        // Admin
        $adminId = DB::table('users')->insertGetId([
            'nama'       => 'Admin Earth Petshop',
            'email'      => 'admin@earthpetshop.com',
            'password'   => Hash::make('password123'),
            'role'       => 'admin',
            'no_hp'      => '081234567890',
            'created_at' => now(),
            'updated_at' => now(),
        ]);

        // Branch users
        $branch1UserId = DB::table('users')->insertGetId([
            'nama'       => 'Cabang Jakarta Selatan',
            'email'      => 'jakarta@earthpetshop.com',
            'password'   => Hash::make('password123'),
            'role'       => 'branch',
            'no_hp'      => '081234567891',
            'created_at' => now(),
            'updated_at' => now(),
        ]);

        $branch2UserId = DB::table('users')->insertGetId([
            'nama'       => 'Cabang Bandung',
            'email'      => 'bandung@earthpetshop.com',
            'password'   => Hash::make('password123'),
            'role'       => 'branch',
            'no_hp'      => '081234567892',
            'created_at' => now(),
            'updated_at' => now(),
        ]);

        // Customer
        DB::table('users')->insert([
            'nama'           => 'Budi Santoso',
            'email'          => 'budi@gmail.com',
            'password'       => Hash::make('password123'),
            'role'           => 'customer',
            'no_hp'          => '081234567893',
            'alamat'         => 'Jl. Sudirman No. 10, Jakarta',
            'destination_id' => 2273,
            'created_at'     => now(),
            'updated_at'     => now(),
        ]);

        // Categories
        $catFood     = DB::table('categories')->insertGetId(['nama' => 'Makanan Kucing', 'icon' => 'ic_food', 'created_at' => now(), 'updated_at' => now()]);
        $catMedicine = DB::table('categories')->insertGetId(['nama' => 'Obat Kucing', 'icon' => 'ic_medicine', 'created_at' => now(), 'updated_at' => now()]);
        $catAccess   = DB::table('categories')->insertGetId(['nama' => 'Perlengkapan', 'icon' => 'ic_accessory', 'created_at' => now(), 'updated_at' => now()]);
        $catToy      = DB::table('categories')->insertGetId(['nama' => 'Mainan Kucing', 'icon' => 'ic_toy', 'created_at' => now(), 'updated_at' => now()]);
        $catSand     = DB::table('categories')->insertGetId(['nama' => 'Pasir Kucing', 'icon' => 'ic_sand', 'created_at' => now(), 'updated_at' => now()]);

        // Branches
        $branch1Id = DB::table('branch')->insertGetId([
            'user_id'        => $branch1UserId,
            'nama_branch'    => 'Earth Petshop Jakarta Selatan',
            'alamat'         => 'Jl. Fatmawati No. 25, Jakarta Selatan',
            'kota'           => 'Jakarta',
            'telepon'        => '02112345678',
            'deskripsi'      => 'Cabang utama Earth Petshop di Jakarta Selatan, menyediakan berbagai kebutuhan kucing.',
            'status'         => 'active',
            'destination_id' => 2273,
            'created_at'     => now(),
            'updated_at'     => now(),
        ]);

        $branch2Id = DB::table('branch')->insertGetId([
            'user_id'        => $branch2UserId,
            'nama_branch'    => 'Earth Petshop Bandung',
            'alamat'         => 'Jl. Dago No. 80, Bandung',
            'kota'           => 'Bandung',
            'telepon'        => '02298765432',
            'deskripsi'      => 'Cabang Earth Petshop di kota Bandung dengan spesialisasi perawatan dan perlengkapan kucing.',
            'status'         => 'active',
            'destination_id' => 1234,
            'created_at'     => now(),
            'updated_at'     => now(),
        ]);

        // Products - Branch 1
        DB::table('product')->insert([
            [
                'branch_id'    => $branch1Id,
                'category_id'  => $catFood,
                'nama_product' => 'Whiskas Tuna 1.2kg',
                'deskripsi'    => 'Makanan kucing dengan rasa tuna segar, kaya protein dan vitamin untuk kucing aktif.',
                'harga'        => 65000,
                'stok'         => 100,
                'berat'        => 1200,
                'is_active'    => true,
                'created_at'   => now(),
                'updated_at'   => now(),
            ],
            [
                'branch_id'    => $branch1Id,
                'category_id'  => $catSand,
                'nama_product' => 'Pasir Bentonite Gumpal Wangi 10L',
                'deskripsi'    => 'Pasir kucing bentonite yang mudah menggumpal dan memiliki aroma lavender yang wangi.',
                'harga'        => 45000,
                'stok'         => 80,
                'berat'        => 10000,
                'is_active'    => true,
                'created_at'   => now(),
                'updated_at'   => now(),
            ],
            [
                'branch_id'    => $branch1Id,
                'category_id'  => $catAccess,
                'nama_product' => 'Kandang Kucing Tingkat 2 Premium',
                'deskripsi'    => 'Kandang kucing 2 lantai dengan desain elegan, mudah dibersihkan dan nyaman.',
                'harga'        => 450000,
                'stok'         => 15,
                'berat'        => 5000,
                'is_active'    => true,
                'created_at'   => now(),
                'updated_at'   => now(),
            ],
            [
                'branch_id'    => $branch1Id,
                'category_id'  => $catToy,
                'nama_product' => 'Tongkat Bulu Mainan Kucing',
                'deskripsi'    => 'Mainan interaktif tongkat berbulu untuk melatih insting berburu kucing peliharaan.',
                'harga'        => 15000,
                'stok'         => 30,
                'berat'        => 100,
                'is_active'    => true,
                'created_at'   => now(),
                'updated_at'   => now(),
            ],
        ]);

        // Products - Branch 2
        DB::table('product')->insert([
            [
                'branch_id'    => $branch2Id,
                'category_id'  => $catFood,
                'nama_product' => 'Royal Canin Kitten 2kg',
                'deskripsi'    => 'Makanan premium khusus untuk anak kucing (kitten) dengan asupan nutrisi lengkap.',
                'harga'        => 285000,
                'stok'         => 60,
                'berat'        => 2000,
                'is_active'    => true,
                'created_at'   => now(),
                'updated_at'   => now(),
            ],
            [
                'branch_id'    => $branch2Id,
                'category_id'  => $catMedicine,
                'nama_product' => 'Obat Cacing Kucing Drontal Cat',
                'deskripsi'    => 'Obat cacing spektrum luas yang ampuh untuk membasmi segala jenis cacing pada kucing.',
                'harga'        => 25000,
                'stok'         => 120,
                'berat'        => 50,
                'is_active'    => true,
                'created_at'   => now(),
                'updated_at'   => now(),
            ],
            [
                'branch_id'    => $branch2Id,
                'category_id'  => $catAccess,
                'nama_product' => 'Pet Cargo Kucing',
                'deskripsi'    => 'Tas pembawa kucing (pet cargo) kuat, berbahan plastik aman untuk travel.',
                'harga'        => 155000,
                'stok'         => 40,
                'berat'        => 1500,
                'is_active'    => true,
                'created_at'   => now(),
                'updated_at'   => now(),
            ],
        ]);
    }
}
