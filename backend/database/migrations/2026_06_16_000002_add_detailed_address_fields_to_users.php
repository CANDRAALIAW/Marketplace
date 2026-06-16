<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::table('users', function (Blueprint $table) {
            $table->string('nama_jalan', 150)->nullable()->after('alamat');
            $table->string('no_rumah', 20)->nullable()->after('nama_jalan');
            $table->string('rt_rw', 20)->nullable()->after('no_rumah');
            $table->string('kelurahan', 100)->nullable()->after('rt_rw');
            $table->string('kecamatan', 100)->nullable()->after('kelurahan');
            $table->string('kota', 100)->nullable()->after('kecamatan');
            $table->string('provinsi', 100)->nullable()->after('kota');
            $table->string('kode_pos', 10)->nullable()->after('provinsi');
        });
    }

    public function down(): void
    {
        Schema::table('users', function (Blueprint $table) {
            $table->dropColumn([
                'nama_jalan',
                'no_rumah',
                'rt_rw',
                'kelurahan',
                'kecamatan',
                'kota',
                'provinsi',
                'kode_pos'
            ]);
        });
    }
};
