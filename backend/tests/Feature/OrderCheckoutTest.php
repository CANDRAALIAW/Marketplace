<?php
 
 namespace Tests\Feature;
 
 use App\Models\User;
 use App\Models\Product;
 use App\Models\Cart;
 use App\Models\CartItem;
 use App\Models\Order;
 use Illuminate\Foundation\Testing\RefreshDatabase;
 use Tests\TestCase;
 
 class OrderCheckoutTest extends TestCase
 {
     use RefreshDatabase;
 
     protected function setUp(): void
     {
         parent::setUp();
         // Seed standard test database
         $this->seed(\Database\Seeders\DatabaseSeeder::class);
     }
 
     public function test_checkout_requires_jasa_pengiriman(): void
     {
         $user = User::where('email', 'budi@gmail.com')->first();
         $product = Product::first();
 
         // Add to cart
         $cart = Cart::create(['user_id' => $user->id]);
         CartItem::create([
             'cart_id' => $cart->cart_id,
             'product_id' => $product->product_id,
             'branch_id' => $product->branch_id,
             'qty' => 1,
             'subtotal' => $product->harga,
         ]);
 
         $response = $this->actingAs($user)
             ->postJson('/api/orders/checkout', [
                 'alamat_pengiriman' => 'Jl. Kebon Jeruk No. 5',
             ]);
 
         $response->assertStatus(422)
             ->assertJsonValidationErrors(['jasa_pengiriman']);
     }
 
     public function test_checkout_calculates_correct_ongkir(): void
     {
         \Illuminate\Support\Facades\Http::fake([
             'https://rajaongkir.komerce.id/api/v1/calculate/domestic-cost' => \Illuminate\Support\Facades\Http::response([
                 'meta' => ['code' => 200, 'message' => 'Success', 'status' => true],
                 'data' => [
                     [
                         'name' => 'JNE',
                         'code' => 'jne',
                         'service' => 'REG',
                         'description' => 'Layanan Reguler',
                         'cost' => 12000,
                         'etd' => '2-3 Hari'
                     ]
                 ]
             ], 200)
         ]);
 
         $user = User::where('email', 'budi@gmail.com')->first();
         $product = Product::first();
 
         // Add to cart
         $cart = Cart::create(['user_id' => $user->id]);
         CartItem::create([
             'cart_id' => $cart->cart_id,
             'product_id' => $product->product_id,
             'branch_id' => $product->branch_id,
             'qty' => 1,
             'subtotal' => $product->harga,
         ]);
 
         $response = $this->actingAs($user)
             ->postJson('/api/orders/checkout', [
                 'alamat_pengiriman' => 'Jl. Kebon Jeruk No. 5',
                 'jasa_pengiriman' => 'JNE Reguler',
             ]);
 
         $response->assertStatus(201)
             ->assertJsonPath('success', true);
 
         $this->assertDatabaseHas('orders', [
             'user_id' => $user->id,
             'jasa_pengiriman' => 'JNE Reguler',
             'ongkir' => 12000,
         ]);
     }
 
     public function test_branch_cannot_cancel_order_via_update_status(): void
     {
         $branchUser = User::where('email', 'jakarta@earthpetshop.com')->first();
         $user = User::where('email', 'budi@gmail.com')->first();
         $order = Order::create([
             'user_id' => $user->id,
             'branch_id' => $branchUser->branch->branch_id,
             'order_code' => 'EP-TEST1',
             'total_harga' => 10000,
             'ongkir' => 5000,
             'status' => 'pending',
             'alamat_pengiriman' => 'Alamat',
             'tanggal_order' => now(),
         ]);
 
         $response = $this->actingAs($branchUser)
             ->putJson("/api/branch/orders/{$order->order_id}/status", [
                 'status' => 'dibatalkan',
             ]);
 
         $response->assertStatus(422);
     }
 
     public function test_branch_can_update_status_to_shipped(): void
     {
         $branchUser = User::where('email', 'jakarta@earthpetshop.com')->first();
         $user = User::where('email', 'budi@gmail.com')->first();
         $order = Order::create([
             'user_id' => $user->id,
             'branch_id' => $branchUser->branch->branch_id,
             'order_code' => 'EP-TEST2',
             'total_harga' => 10000,
             'ongkir' => 5000,
             'status' => 'diproses',
             'alamat_pengiriman' => 'Alamat',
             'tanggal_order' => now(),
         ]);
 
         $response = $this->actingAs($branchUser)
             ->putJson("/api/branch/orders/{$order->order_id}/status", [
                 'status' => 'dikirim',
             ]);
 
         $response->assertStatus(200)
             ->assertJsonPath('success', true);
 
         $this->assertEquals('dikirim', $order->fresh()->status);
     }
 
     public function test_customer_can_complete_shipped_order_and_submit_review(): void
     {
         $branchUser = User::where('email', 'jakarta@earthpetshop.com')->first();
         $user = User::where('email', 'budi@gmail.com')->first();
         $product = Product::first();
         
         $order = Order::create([
             'user_id' => $user->id,
             'branch_id' => $branchUser->branch->branch_id,
             'order_code' => 'EP-TEST3',
             'total_harga' => $product->harga,
             'ongkir' => 5000,
             'status' => 'dikirim',
             'alamat_pengiriman' => 'Alamat',
             'tanggal_order' => now(),
         ]);
 
         \App\Models\OrderItem::create([
             'order_id' => $order->order_id,
             'product_id' => $product->product_id,
             'qty' => 1,
             'harga_satuan' => $product->harga,
             'subtotal' => $product->harga,
         ]);
 
         // 1. Complete order
         $response = $this->actingAs($user)
             ->postJson("/api/orders/{$order->order_id}/complete");
 
         $response->assertStatus(200)
             ->assertJsonPath('success', true);
 
         $this->assertEquals('selesai', $order->fresh()->status);
 
         // 2. Submit review
         $responseReview = $this->actingAs($user)
             ->postJson("/api/reviews", [
                 'product_id' => $product->product_id,
                 'order_id' => $order->order_id,
                 'rating' => 5,
                 'komentar' => 'Sangat bagus!',
             ]);
 
         $responseReview->assertStatus(201)
             ->assertJsonPath('success', true);
 
         $this->assertDatabaseHas('review', [
             'product_id' => $product->product_id,
             'order_id' => $order->order_id,
             'rating' => 5,
             'komentar' => 'Sangat bagus!',
         ]);
     }
 }
