<?php

namespace App\Http\Controllers;

use App\Models\Branch;
use App\Models\User;
use App\Models\Cart;
use App\Models\Wishlist;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Hash;
use Illuminate\Support\Facades\Validator;

class BranchController extends Controller
{
    public function index(Request $request)
    {
        $query = Branch::with('user:id,nama,email,no_hp')
            ->where('status', 'active');

        if ($request->kota) {
            $query->where('kota', 'like', "%{$request->kota}%");
        }
        if ($request->search) {
            $query->where('nama_branch', 'like', "%{$request->search}%");
        }

        $branches = $query->paginate(10);
        return response()->json(['success' => true, 'data' => $branches]);
    }

    public function show($id)
    {
        $branch = Branch::with([
            'user:id,nama,email,no_hp',
            'products' => fn($q) => $q->active()->with('category:id,nama')->latest()->limit(10),
        ])->findOrFail($id);

        return response()->json(['success' => true, 'data' => $branch]);
    }

    public function adminIndex(Request $request)
    {
        $branches = Branch::with('user:id,nama,email,no_hp')
            ->when($request->status, fn($q) => $q->where('status', $request->status))
            ->latest()
            ->paginate(15);

        return response()->json(['success' => true, 'data' => $branches]);
    }

    public function verify(Request $request, $id)
    {
        $validator = Validator::make($request->all(), [
            'status' => 'required|in:active,suspended,pending',
        ]);

        if ($validator->fails()) {
            return response()->json(['success' => false, 'message' => $validator->errors()->first()], 422);
        }

        $branch = Branch::findOrFail($id);
        $branch->update(['status' => $request->status]);

        return response()->json([
            'success' => true,
            'message' => 'Status cabang diperbarui',
            'data'    => $branch,
        ]);
    }

    public function registerBranch(Request $request)
    {
        $validator = Validator::make($request->all(), [
            'nama'        => 'required|string|max:100',
            'email'       => 'required|email|unique:users,email',
            'password'    => 'required|string|min:6',
            'nama_branch' => 'required|string|max:100',
            'alamat'      => 'nullable|string',
            'kota'        => 'nullable|string|max:100',
            'telepon'     => 'nullable|string|max:20',
            'deskripsi'   => 'nullable|string',
            'destination_id' => 'nullable|integer',
        ]);

        if ($validator->fails()) {
            return response()->json(['success' => false, 'message' => $validator->errors()->first()], 422);
        }

        $user = User::create([
            'nama'     => $request->nama,
            'email'    => $request->email,
            'password' => Hash::make($request->password),
            'role'     => 'branch',
            'no_hp'    => $request->telepon,
        ]);

        $branch = Branch::create([
            'user_id'     => $user->id,
            'nama_branch' => $request->nama_branch,
            'alamat'      => $request->alamat,
            'kota'        => $request->kota,
            'telepon'     => $request->telepon,
            'deskripsi'   => $request->deskripsi,
            'status'      => 'pending',
            'destination_id' => $request->destination_id,
        ]);

        return response()->json([
            'success' => true,
            'message' => 'Cabang didaftarkan, menunggu verifikasi admin',
            'data'    => ['user' => $user, 'branch' => $branch],
        ], 201);
    }

    public function updateBranch(Request $request)
    {
        $branch = $request->user()->branch;
        if (!$branch) {
            return response()->json(['success' => false, 'message' => 'Cabang tidak ditemukan'], 404);
        }

        $branch->update($request->only(['nama_branch', 'alamat', 'kota', 'telepon', 'deskripsi', 'destination_id']));

        if ($request->hasFile('logo')) {
            $logoPath    = $request->file('logo')->store('branches', 'public');
            $branch->logo = $logoPath;
            $branch->save();
        }

        return response()->json(['success' => true, 'message' => 'Profil cabang diperbarui', 'data' => $branch]);
    }

    public function dashboard(Request $request)
    {
        $branch = $request->user()->branch;
        if (!$branch) {
            return response()->json(['success' => false, 'message' => 'Cabang tidak ditemukan'], 404);
        }

        $totalProduk  = $branch->products()->count();
        $totalPesanan = $branch->orders()->count();
        $totalPendapatan = $branch->orders()->where('status', 'selesai')->sum('total_harga');
        $pesananBaru  = $branch->orders()->where('status', 'dibayar')->count();

        $recentOrders = $branch->orders()
            ->with('user:id,nama,no_hp')
            ->latest()
            ->limit(5)
            ->get();

        return response()->json([
            'success' => true,
            'data'    => [
                'total_produk'     => $totalProduk,
                'total_pesanan'    => $totalPesanan,
                'total_pendapatan' => $totalPendapatan,
                'pesanan_baru'     => $pesananBaru,
                'recent_orders'    => $recentOrders,
            ],
        ]);
    }

    public function store(Request $request)
    {
        $validator = Validator::make($request->all(), [
            'nama'        => 'required|string|max:100',
            'email'       => 'required|email|unique:users,email',
            'password'    => 'required|string|min:6',
            'nama_branch' => 'required|string|max:100',
            'alamat'      => 'nullable|string',
            'kota'        => 'nullable|string|max:100',
            'telepon'     => 'nullable|string|max:20',
            'deskripsi'   => 'nullable|string',
            'destination_id' => 'nullable|integer',
        ]);

        if ($validator->fails()) {
            return response()->json(['success' => false, 'message' => $validator->errors()->first()], 422);
        }

        $user = User::create([
            'nama'     => $request->nama,
            'email'    => $request->email,
            'password' => Hash::make($request->password),
            'role'     => 'branch',
            'no_hp'    => $request->telepon,
            'alamat'   => $request->alamat,
        ]);

        $branch = Branch::create([
            'user_id'     => $user->id,
            'nama_branch' => $request->nama_branch,
            'alamat'      => $request->alamat,
            'kota'        => $request->kota,
            'telepon'     => $request->telepon,
            'deskripsi'   => $request->deskripsi,
            'status'      => 'active',
            'destination_id' => $request->destination_id,
        ]);

        return response()->json([
            'success' => true,
            'message' => 'Cabang baru berhasil ditambahkan',
            'data'    => ['user' => $user, 'branch' => $branch],
        ], 201);
    }

    public function destroy($id)
    {
        $branch = Branch::findOrFail($id);
        $user = $branch->user;
        
        $branch->delete();
        if ($user) {
            $user->delete();
        }

        return response()->json([
            'success' => true,
            'message' => 'Cabang berhasil dihapus',
        ]);
    }
}
