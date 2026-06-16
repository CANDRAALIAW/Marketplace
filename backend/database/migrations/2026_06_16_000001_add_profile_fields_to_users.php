<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::table('users', function (Blueprint $table) {
            $table->enum('jenis_kelamin', ['laki-laki', 'perempuan'])->nullable()->after('no_hp');
            $table->date('tanggal_lahir')->nullable()->after('jenis_kelamin');
            $table->string('no_hp_alternatif', 20)->nullable()->after('tanggal_lahir');
            $table->string('catatan_pengiriman', 255)->nullable()->after('alamat');
        });
    }

    public function down(): void
    {
        Schema::table('users', function (Blueprint $table) {
            $table->dropColumn(['jenis_kelamin', 'tanggal_lahir', 'no_hp_alternatif', 'catatan_pengiriman']);
        });
    }
};
