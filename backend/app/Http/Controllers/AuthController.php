<?php

namespace App\Http\Controllers;

use App\Models\User;
use App\Models\Cart;
use App\Models\Wishlist;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Hash;
use Illuminate\Support\Facades\Validator;

class AuthController extends Controller
{
    public function register(Request $request)
    {
        $validator = Validator::make($request->all(), [
            'nama'     => 'required|string|max:100',
            'email'    => 'required|email|unique:users,email',
            'password' => 'required|string|min:6|confirmed',
            'no_hp'    => 'nullable|string|max:20',
            'alamat'   => 'nullable|string',
        ]);

        if ($validator->fails()) {
            return response()->json(['success' => false, 'message' => $validator->errors()->first()], 422);
        }

        $user = User::create([
            'nama'     => $request->nama,
            'email'    => $request->email,
            'password' => Hash::make($request->password),
            'no_hp'    => $request->no_hp,
            'alamat'   => $request->alamat,
            'role'     => 'customer',
        ]);

        // Auto create cart & wishlist
        Cart::create(['user_id' => $user->id]);
        Wishlist::create(['user_id' => $user->id]);

        $token = $user->createToken('auth_token')->plainTextToken;

        return response()->json([
            'success' => true,
            'message' => 'Registrasi berhasil',
            'data'    => [
                'user'  => $user,
                'token' => $token,
            ],
        ], 201);
    }

    public function login(Request $request)
    {
        $validator = Validator::make($request->all(), [
            'email'    => 'required|email',
            'password' => 'required|string',
        ]);

        if ($validator->fails()) {
            return response()->json(['success' => false, 'message' => $validator->errors()->first()], 422);
        }

        $user = User::where('email', $request->email)->first();

        if (!$user || !Hash::check($request->password, $user->password)) {
            return response()->json(['success' => false, 'message' => 'Email atau password salah'], 401);
        }

        // Update FCM token jika ada
        if ($request->fcm_token) {
            $user->update(['fcm_token' => $request->fcm_token]);
        }

        $token = $user->createToken('auth_token')->plainTextToken;

        $user->load('shippingDestination');
        if ($user->role === 'branch' && $user->branch) {
            $user->branch->load('shippingDestination');
        }

        $userData = $user->toArray();
        $userData['orders_count'] = $user->orders()->count();
        $userData['wishlist_count'] = $user->wishlist ? $user->wishlist->items()->count() : 0;
        if ($user->role === 'branch') {
            $userData['branch'] = $user->branch;
        }

        return response()->json([
            'success' => true,
            'message' => 'Login berhasil',
            'data'    => [
                'user'  => $userData,
                'token' => $token,
            ],
        ]);
    }

    public function logout(Request $request)
    {
        $request->user()->currentAccessToken()->delete();
        return response()->json(['success' => true, 'message' => 'Logout berhasil']);
    }

    public function profile(Request $request)
    {
        $user = $request->user();
        $user->load('shippingDestination');
        if ($user->role === 'branch' && $user->branch) {
            $user->branch->load('shippingDestination');
        }
        $data = $user->toArray();
        $data['orders_count'] = $user->orders()->count();
        $data['wishlist_count'] = $user->wishlist ? $user->wishlist->items()->count() : 0;
        if ($user->role === 'branch') {
            $data['branch'] = $user->branch;
        }
        return response()->json(['success' => true, 'data' => $data]);
    }

    public function updateProfile(Request $request)
    {
        $user      = $request->user();
        $validator = Validator::make($request->all(), [
            'nama'                => 'sometimes|string|max:100',
            'no_hp'               => 'sometimes|string|max:20',
            'no_hp_alternatif'    => 'nullable|string|max:20',
            'alamat'              => 'sometimes|string',
            'catatan_pengiriman'  => 'nullable|string|max:255',
            'latitude'            => 'nullable|numeric',
            'longitude'           => 'nullable|numeric',
            'avatar'              => 'nullable|image|max:2048',
            'destination_id'      => 'nullable|integer',
            'jenis_kelamin'       => 'nullable|in:laki-laki,perempuan',
            'tanggal_lahir'       => 'nullable|date',
            'nama_jalan'          => 'nullable|string|max:150',
            'no_rumah'            => 'nullable|string|max:20',
            'rt_rw'               => 'nullable|string|max:20',
            'kelurahan'           => 'nullable|string|max:100',
            'kecamatan'           => 'nullable|string|max:100',
            'kota'                => 'nullable|string|max:100',
            'provinsi'            => 'nullable|string|max:100',
            'kode_pos'            => 'nullable|string|max:10',
        ]);

        if ($validator->fails()) {
            return response()->json(['success' => false, 'message' => $validator->errors()->first()], 422);
        }

        $user->update($request->only([
            'nama', 'no_hp', 'no_hp_alternatif', 'alamat', 'catatan_pengiriman',
            'latitude', 'longitude', 'destination_id',
            'jenis_kelamin', 'tanggal_lahir',
            'nama_jalan', 'no_rumah', 'rt_rw', 'kelurahan', 'kecamatan', 'kota', 'provinsi', 'kode_pos',
        ]));

        if ($request->hasAny(['nama_jalan', 'no_rumah', 'rt_rw', 'kelurahan', 'kecamatan', 'kota', 'provinsi', 'kode_pos'])) {
            $alamatParts = [];
            if ($user->nama_jalan) $alamatParts[] = $user->nama_jalan;
            if ($user->no_rumah)   $alamatParts[] = 'No. ' . $user->no_rumah;
            if ($user->rt_rw)      $alamatParts[] = 'RT/RW ' . $user->rt_rw;
            if ($user->kelurahan)  $alamatParts[] = 'Kel. ' . $user->kelurahan;
            if ($user->kecamatan)  $alamatParts[] = 'Kec. ' . $user->kecamatan;
            if ($user->kota)       $alamatParts[] = $user->kota;
            if ($user->provinsi)   $alamatParts[] = $user->provinsi;
            if ($user->kode_pos)   $alamatParts[] = $user->kode_pos;

            if (!empty($alamatParts)) {
                $user->alamat = implode(', ', $alamatParts);
                $user->save();
            }
        }

        if ($request->hasFile('avatar')) {
            $avatarPath = $request->file('avatar')->store('avatars', 'public');
            $user->avatar = $avatarPath;
            $user->save();
        }

        $user->load('shippingDestination');
        $data = $user->toArray();
        $data['orders_count'] = $user->orders()->count();
        $data['wishlist_count'] = $user->wishlist ? $user->wishlist->items()->count() : 0;
        return response()->json(['success' => true, 'message' => 'Profil diperbarui', 'data' => $data]);
    }

    public function updateFcmToken(Request $request)
    {
        $request->user()->update(['fcm_token' => $request->fcm_token]);
        return response()->json(['success' => true, 'message' => 'FCM token diperbarui']);
    }
}
