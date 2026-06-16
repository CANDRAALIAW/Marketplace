<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::table('payment', function (Blueprint $table) {
            // QRIS string bisa > 255 karakter, ubah ke TEXT
            $table->text('snap_token')->nullable()->change();
        });
    }

    public function down(): void
    {
        Schema::table('payment', function (Blueprint $table) {
            $table->string('snap_token', 255)->nullable()->change();
        });
    }
};
