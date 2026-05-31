<?php

namespace Tests\Feature;

use App\Models\User;
use App\Models\Product;
use App\Models\Order;
use App\Models\Payment;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Tests\TestCase;

class PaymentTest extends TestCase
{
    use RefreshDatabase;

    protected function setUp(): void
    {
        parent::setUp();
        $this->seed(\Database\Seeders\DatabaseSeeder::class);
    }

    public function test_create_payment_returns_payment_url(): void
    {
        $user = User::where('email', 'budi@gmail.com')->first();
        $product = Product::first();

        // Create order
        $order = Order::create([
            'user_id' => $user->id,
            'branch_id' => $product->branch_id,
            'order_code' => 'ORD-' . time(),
            'total_harga' => $product->harga,
            'ongkir' => 10000,
            'jasa_pengiriman' => 'J&T Express',
            'status' => 'pending',
            'alamat_pengiriman' => 'Jl. Kebon Jeruk No. 5',
        ]);

        $response = $this->actingAs($user)
            ->postJson('/api/payments/create', [
                'order_id' => $order->order_id,
            ]);

        $response->assertStatus(200)
            ->assertJsonPath('success', true)
            ->assertJsonStructure([
                'success',
                'message',
                'data' => [
                    'payment_id',
                    'order_code',
                    'jumlah_bayar',
                    'status',
                    'snap_token',
                    'payment_url',
                    'payment_methods',
                ]
            ]);

        $this->assertDatabaseHas('payment', [
            'order_id' => $order->order_id,
        ]);
        
        $payment = Payment::where('order_id', $order->order_id)->first();
        $this->assertNotNull($payment);
        
        if (config('services.midtrans.server_key')) {
            $this->assertNotNull($payment->snap_token);
            $this->assertNotNull($payment->payment_url);
        }
    }
}
