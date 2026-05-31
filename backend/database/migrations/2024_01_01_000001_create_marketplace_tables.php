<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::dropIfExists('wishlist_item');
        Schema::dropIfExists('wishlist');
        Schema::dropIfExists('notification');
        Schema::dropIfExists('review');
        Schema::dropIfExists('payment');
        Schema::dropIfExists('order_item');
        Schema::dropIfExists('orders');
        Schema::dropIfExists('cart_item');
        Schema::dropIfExists('cart');
        Schema::dropIfExists('product');
        Schema::dropIfExists('branch');
        Schema::dropIfExists('users');
        Schema::dropIfExists('report');
        Schema::dropIfExists('categories');
        Schema::dropIfExists('personal_access_tokens');

        // Users
        Schema::create('users', function (Blueprint $table) {
            $table->id();
            $table->string('nama', 100);
            $table->string('email', 100)->unique();
            $table->string('password', 255);
            $table->string('no_hp', 20)->nullable();
            $table->text('alamat')->nullable();
            $table->decimal('latitude', 10, 8)->nullable();
            $table->decimal('longitude', 11, 8)->nullable();
            $table->enum('role', ['admin', 'branch', 'customer'])->default('customer');
            $table->string('avatar', 255)->nullable();
            $table->string('fcm_token', 255)->nullable();
            $table->timestamp('email_verified_at')->nullable();
            $table->rememberToken();
            $table->timestamps();
        });

        // Categories
        Schema::create('categories', function (Blueprint $table) {
            $table->id();
            $table->string('nama', 100);
            $table->string('icon', 255)->nullable();
            $table->unsignedBigInteger('parent_id')->nullable();
            $table->timestamps();
        });

        // Branches
        Schema::create('branch', function (Blueprint $table) {
            $table->id('branch_id');
            $table->unsignedBigInteger('user_id')->nullable();
            $table->string('nama_branch', 100);
            $table->text('alamat')->nullable();
            $table->string('kota', 100)->nullable();
            $table->string('telepon', 20)->nullable();
            $table->string('logo', 255)->nullable();
            $table->string('deskripsi', 500)->nullable();
            $table->decimal('rating_avg', 3, 2)->default(0);
            $table->enum('status', ['pending', 'active', 'suspended'])->default('pending');
            $table->timestamps();

            $table->foreign('user_id')->references('id')->on('users')->nullOnDelete();
        });

        // Products
        Schema::create('product', function (Blueprint $table) {
            $table->id('product_id');
            $table->unsignedBigInteger('branch_id')->nullable();
            $table->unsignedBigInteger('category_id')->nullable();
            $table->string('nama_product', 100);
            $table->text('deskripsi')->nullable();
            $table->decimal('harga', 10, 2);
            $table->integer('stok')->default(0);
            $table->string('gambar', 255)->nullable();
            $table->json('gambar_list')->nullable();
            $table->integer('berat')->default(100)->comment('gram');
            $table->decimal('rating_avg', 3, 2)->default(0);
            $table->integer('terjual')->default(0);
            $table->boolean('is_active')->default(true);
            $table->timestamps();

            $table->foreign('branch_id')->references('branch_id')->on('branch')->nullOnDelete();
            $table->foreign('category_id')->references('id')->on('categories')->nullOnDelete();
        });

        // Cart
        Schema::create('cart', function (Blueprint $table) {
            $table->id('cart_id');
            $table->unsignedBigInteger('user_id')->nullable();
            $table->timestamps();

            $table->foreign('user_id')->references('id')->on('users')->cascadeOnDelete();
        });

        // Cart Items
        Schema::create('cart_item', function (Blueprint $table) {
            $table->id('cart_item_id');
            $table->unsignedBigInteger('cart_id')->nullable();
            $table->unsignedBigInteger('product_id')->nullable();
            $table->unsignedBigInteger('branch_id')->nullable();
            $table->integer('qty');
            $table->decimal('subtotal', 10, 2)->nullable();
            $table->timestamps();

            $table->foreign('cart_id')->references('cart_id')->on('cart')->cascadeOnDelete();
            $table->foreign('product_id')->references('product_id')->on('product')->nullOnDelete();
            $table->foreign('branch_id')->references('branch_id')->on('branch')->nullOnDelete();
        });

        // Orders
        Schema::create('orders', function (Blueprint $table) {
            $table->id('order_id');
            $table->unsignedBigInteger('user_id')->nullable();
            $table->unsignedBigInteger('branch_id')->nullable();
            $table->string('order_code', 50)->unique()->nullable();
            $table->datetime('tanggal_order')->useCurrent();
            $table->decimal('total_harga', 10, 2)->nullable();
            $table->decimal('ongkir', 10, 2)->default(0);
            $table->string('jasa_pengiriman', 100)->nullable();
            $table->enum('status', ['pending', 'dibayar', 'butuh_refund', 'diproses', 'dikirim', 'selesai', 'dibatalkan'])->default('pending');
            $table->text('alamat_pengiriman')->nullable();
            $table->string('catatan', 255)->nullable();
            $table->timestamps();

            $table->foreign('user_id')->references('id')->on('users')->nullOnDelete();
            $table->foreign('branch_id')->references('branch_id')->on('branch')->nullOnDelete();
        });

        // Order Items
        Schema::create('order_item', function (Blueprint $table) {
            $table->id('order_item_id');
            $table->unsignedBigInteger('order_id')->nullable();
            $table->unsignedBigInteger('product_id')->nullable();
            $table->integer('qty');
            $table->decimal('harga_satuan', 10, 2);
            $table->decimal('subtotal', 10, 2);
            $table->timestamps();

            $table->foreign('order_id')->references('order_id')->on('orders')->cascadeOnDelete();
            $table->foreign('product_id')->references('product_id')->on('product')->nullOnDelete();
        });

        // Payments
        Schema::create('payment', function (Blueprint $table) {
            $table->id('payment_id');
            $table->unsignedBigInteger('order_id')->nullable();
            $table->string('metode_pembayaran', 50)->nullable();
            $table->datetime('tanggal_bayar')->nullable();
            $table->decimal('jumlah_bayar', 10, 2)->nullable();
            $table->enum('status', ['pending', 'berhasil', 'gagal', 'expired', 'refund'])->default('pending');
            $table->string('transaction_id', 100)->nullable();
            $table->text('payment_url')->nullable();
            $table->string('snap_token', 255)->nullable();
            $table->timestamps();

            $table->foreign('order_id')->references('order_id')->on('orders')->cascadeOnDelete();
        });

        // Reviews
        Schema::create('review', function (Blueprint $table) {
            $table->id('review_id');
            $table->unsignedBigInteger('user_id')->nullable();
            $table->unsignedBigInteger('product_id')->nullable();
            $table->unsignedBigInteger('order_id')->nullable();
            $table->integer('rating')->default(5);
            $table->text('komentar')->nullable();
            $table->timestamps();

            $table->foreign('user_id')->references('id')->on('users')->nullOnDelete();
            $table->foreign('product_id')->references('product_id')->on('product')->cascadeOnDelete();
        });

        // Wishlist
        Schema::create('wishlist', function (Blueprint $table) {
            $table->id('wishlist_id');
            $table->unsignedBigInteger('user_id')->nullable();
            $table->timestamps();

            $table->foreign('user_id')->references('id')->on('users')->cascadeOnDelete();
        });

        // Wishlist Items
        Schema::create('wishlist_item', function (Blueprint $table) {
            $table->id('wishlist_item_id');
            $table->unsignedBigInteger('wishlist_id')->nullable();
            $table->unsignedBigInteger('product_id')->nullable();
            $table->timestamps();

            $table->foreign('wishlist_id')->references('wishlist_id')->on('wishlist')->cascadeOnDelete();
            $table->foreign('product_id')->references('product_id')->on('product')->cascadeOnDelete();
        });

        // Notifications
        Schema::create('notification', function (Blueprint $table) {
            $table->id('notification_id');
            $table->unsignedBigInteger('user_id')->nullable();
            $table->string('title', 100)->nullable();
            $table->text('pesan')->nullable();
            $table->string('type', 50)->nullable(); // order_new, order_status, promo
            $table->enum('status_baca', ['belum', 'sudah'])->default('belum');
            $table->json('data')->nullable();
            $table->timestamps();

            $table->foreign('user_id')->references('id')->on('users')->cascadeOnDelete();
        });

        // Report
        Schema::create('report', function (Blueprint $table) {
            $table->id('report_id');
            $table->unsignedBigInteger('branch_id')->nullable();
            $table->string('judul', 100)->nullable();
            $table->text('isi_laporan')->nullable();
            $table->datetime('tanggal_laporan')->useCurrent();
            $table->timestamps();

            $table->foreign('branch_id')->references('branch_id')->on('branch')->nullOnDelete();
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('report');
        Schema::dropIfExists('notification');
        Schema::dropIfExists('wishlist_item');
        Schema::dropIfExists('wishlist');
        Schema::dropIfExists('review');
        Schema::dropIfExists('payment');
        Schema::dropIfExists('order_item');
        Schema::dropIfExists('orders');
        Schema::dropIfExists('cart_item');
        Schema::dropIfExists('cart');
        Schema::dropIfExists('product');
        Schema::dropIfExists('branch');
        Schema::dropIfExists('categories');
        Schema::dropIfExists('users');
    }
};
