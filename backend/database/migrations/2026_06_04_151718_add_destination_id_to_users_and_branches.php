<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    /**
     * Run the migrations.
     */
    public function up(): void
    {
        Schema::table('users', function (Blueprint $table) {
            $table->unsignedBigInteger('destination_id')->nullable()->after('alamat');
        });
        Schema::table('branch', function (Blueprint $table) {
            $table->unsignedBigInteger('destination_id')->nullable()->after('alamat');
        });
    }

    /**
     * Reverse the migrations.
     */
    public function down(): void
    {
        Schema::table('users', function (Blueprint $table) {
            $table->dropColumn('destination_id');
        });
        Schema::table('branch', function (Blueprint $table) {
            $table->dropColumn('destination_id');
        });
    }
};
