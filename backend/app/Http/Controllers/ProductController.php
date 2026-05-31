<?php

namespace App\Http\Controllers;

use App\Models\Product;
use App\Models\Branch;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Validator;
use Illuminate\Support\Facades\Storage;

class ProductController extends Controller
{
    public function index(Request $request)
    {
        $query = Product::with(['branch:branch_id,nama_branch,kota,logo', 'category:id,nama,icon'])
            ->active();

        // Search multi-kriteria
        if ($request->search) {
            $query->search($request->search);
        }
        if ($request->category_id) {
            $query->where('category_id', $request->category_id);
        }
        if ($request->min_price) {
            $query->where('harga', '>=', $request->min_price);
        }
        if ($request->max_price) {
            $query->where('harga', '<=', $request->max_price);
        }
        if ($request->branch_id) {
            $query->where('branch_id', $request->branch_id);
        }
        if ($request->kota) {
            $query->whereHas('branch', fn($q) => $q->where('kota', 'like', "%{$request->kota}%"));
        }

        // Sorting
        switch ($request->sort) {
            case 'price_asc':
                $query->orderBy('harga', 'asc');
                break;
            case 'price_desc':
                $query->orderBy('harga', 'desc');
                break;
            case 'rating':
                $query->orderBy('rating_avg', 'desc');
                break;
            case 'terlaris':
                $query->orderBy('terjual', 'desc');
                break;
            default:
                $query->latest();
        }

        $products = $query->paginate($request->per_page ?? 15);

        return response()->json([
            'success' => true,
            'data'    => $products,
        ]);
    }

    public function show($id)
    {
        $product = Product::with([
            'branch:branch_id,nama_branch,kota,telepon,logo,rating_avg',
            'category:id,nama',
            'reviews.user:id,nama,avatar',
        ])->findOrFail($id);

        return response()->json(['success' => true, 'data' => $product]);
    }

    public function store(Request $request)
    {
        $user   = $request->user();
        $branch = $user->branch;

        if (!$branch || $branch->status !== 'active') {
            return response()->json(['success' => false, 'message' => 'Cabang belum aktif'], 403);
        }

        $validator = Validator::make($request->all(), [
            'nama_product' => 'required|string|max:100',
            'harga'        => 'required|numeric|min:0',
            'stok'         => 'required|integer|min:0',
            'deskripsi'    => 'nullable|string',
            'category_id'  => 'nullable|exists:categories,id',
            'berat'        => 'nullable|integer|min:0',
            'gambar'       => 'nullable|image|max:2048',
        ]);

        if ($validator->fails()) {
            return response()->json(['success' => false, 'message' => $validator->errors()->first()], 422);
        }

        $gambarPath = null;
        if ($request->hasFile('gambar')) {
            $gambarPath = $request->file('gambar')->store('products', 'public');
        }

        $product = Product::create([
            'branch_id'    => $branch->branch_id,
            'category_id'  => $request->category_id,
            'nama_product' => $request->nama_product,
            'deskripsi'    => $request->deskripsi,
            'harga'        => $request->harga,
            'stok'         => $request->stok,
            'berat'        => $request->berat ?? 100,
            'gambar'       => $gambarPath,
            'is_active'    => true,
        ]);

        return response()->json(['success' => true, 'message' => 'Produk ditambahkan', 'data' => $product], 201);
    }

    public function update(Request $request, $id)
    {
        $user    = $request->user();
        $branch  = $user->branch;
        $product = Product::where('product_id', $id)->where('branch_id', $branch->branch_id)->firstOrFail();

        $product->update($request->only([
            'nama_product', 'deskripsi', 'harga', 'stok', 'category_id', 'berat', 'is_active',
        ]));

        if ($request->hasFile('gambar')) {
            $gambarPath        = $request->file('gambar')->store('products', 'public');
            $product->gambar   = $gambarPath;
            $product->save();
        }

        return response()->json(['success' => true, 'message' => 'Produk diperbarui', 'data' => $product]);
    }

    public function destroy(Request $request, $id)
    {
        $branch  = $request->user()->branch;
        $product = Product::where('product_id', $id)->where('branch_id', $branch->branch_id)->firstOrFail();
        $product->update(['is_active' => false]);

        return response()->json(['success' => true, 'message' => 'Produk dihapus']);
    }

    public function branchProducts(Request $request)
    {
        $branch   = $request->user()->branch;
        $products = Product::where('branch_id', $branch->branch_id)
            ->with('category:id,nama')
            ->latest()
            ->paginate(20);

        return response()->json(['success' => true, 'data' => $products]);
    }

    public function featured()
    {
        $products = Product::with(['branch:branch_id,nama_branch,kota', 'category:id,nama'])
            ->active()
            ->orderBy('terjual', 'desc')
            ->limit(10)
            ->get();

        return response()->json(['success' => true, 'data' => $products]);
    }
}
