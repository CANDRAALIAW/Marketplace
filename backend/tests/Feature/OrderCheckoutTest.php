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
 }
