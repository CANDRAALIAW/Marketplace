<?php
 
 namespace Tests\Feature;
 
 use App\Models\User;
 use Illuminate\Foundation\Testing\RefreshDatabase;
 use Illuminate\Http\UploadedFile;
 use Illuminate\Support\Facades\Storage;
 use Tests\TestCase;
 
 class UserProfileTest extends TestCase
 {
     use RefreshDatabase;
 
     protected function setUp(): void
     {
         parent::setUp();
         $this->seed(\Database\Seeders\DatabaseSeeder::class);
     }
 
     public function test_user_can_update_profile_text_fields(): void
     {
         $user = User::where('email', 'budi@gmail.com')->first();
 
         $response = $this->actingAs($user)
             ->postJson('/api/auth/profile', [
                 'nama' => 'Budi Santoso Baru',
                 'no_hp' => '089999999999',
                 'alamat' => 'Jl. Baru No. 12',
                 'latitude' => -6.200000,
                 'longitude' => 106.816666,
             ]);
 
         $response->assertStatus(200)
             ->assertJsonPath('success', true);
 
         $this->assertDatabaseHas('users', [
             'id' => $user->id,
             'nama' => 'Budi Santoso Baru',
             'no_hp' => '089999999999',
             'alamat' => 'Jl. Baru No. 12',
             'latitude' => -6.200000,
             'longitude' => 106.816666,
         ]);
     }
 
     public function test_user_can_upload_avatar(): void
     {
         Storage::fake('public');
 
         $user = User::where('email', 'budi@gmail.com')->first();
         $avatar = UploadedFile::fake()->create('avatar.jpg', 100, 'image/jpeg');
 
         $response = $this->actingAs($user)
             ->postJson('/api/auth/profile', [
                 'avatar' => $avatar,
             ]);
 
         $response->assertStatus(200)
             ->assertJsonPath('success', true);
 
         $user->refresh();
         $this->assertNotNull($user->avatar);
         Storage::disk('public')->assertExists($user->avatar);
     }
 }
