<?php

namespace App\Http\Controllers;

use App\Models\Cart;
use App\Models\CartItem;
use App\Models\Product;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Validator;

class CartController extends Controller
{
    public function index(Request $request)
    {
        $user = $request->user();
        $cart = Cart::firstOrCreate(['user_id' => $user->id]);

        $items = CartItem::where('cart_id', $cart->cart_id)
            ->with([
                'product:product_id,nama_product,harga,gambar,stok,is_active',
                'branch:branch_id,nama_branch,kota,logo',
            ])
            ->get();

        // Hapus cart items yang produknya sudah tidak aktif
        $inactiveItems = $items->filter(fn($item) => !$item->product || !$item->product->is_active);
        if ($inactiveItems->isNotEmpty()) {
            CartItem::whereIn('cart_item_id', $inactiveItems->pluck('cart_item_id'))->delete();
            $items = $items->filter(fn($item) => $item->product && $item->product->is_active)->values();
        }

        // Group by branch
        $grouped = $items->groupBy('branch_id')->map(function ($branchItems) {
            $branch = $branchItems->first()->branch;
            return [
                'branch'       => $branch,
                'items'        => $branchItems->values(),
                'branch_total' => $branchItems->sum('subtotal'),
            ];
        })->values();

        return response()->json([
            'success' => true,
            'data'    => [
                'cart_id'          => $cart->cart_id,
                'branches'         => $grouped,
                'grand_total'      => $items->sum('subtotal'),
                'item_count'       => (int) $items->sum('qty'),
                'removed_inactive' => $inactiveItems->count(), // info ke client jika ada yang dihapus
            ],
        ]);
    }

    public function add(Request $request)
    {
        $validator = Validator::make($request->all(), [
            'product_id' => 'required|integer',
            'qty'        => 'required|integer|min:1',
        ]);

        if ($validator->fails()) {
            return response()->json(['success' => false, 'message' => $validator->errors()->first()], 422);
        }

        $product = Product::findOrFail($request->product_id);

        if (!$product->is_active) {
            return response()->json(['success' => false, 'message' => 'Produk tidak tersedia'], 400);
        }

        $cart     = Cart::firstOrCreate(['user_id' => $request->user()->id]);
        $cartItem = CartItem::where('cart_id', $cart->cart_id)
            ->where('product_id', $product->product_id)
            ->first();

        if ($cartItem) {
            $newQty = $cartItem->qty + $request->qty;
            if ($newQty > $product->stok) {
                return response()->json(['success' => false, 'message' => 'Stok tidak mencukupi'], 400);
            }
            $cartItem->update(['qty' => $newQty, 'subtotal' => $product->harga * $newQty]);
        } else {
            if ($request->qty > $product->stok) {
                return response()->json(['success' => false, 'message' => 'Stok tidak mencukupi'], 400);
            }
            $cartItem = CartItem::create([
                'cart_id'    => $cart->cart_id,
                'product_id' => $product->product_id,
                'branch_id'  => $product->branch_id,
                'qty'        => $request->qty,
                'subtotal'   => $product->harga * $request->qty,
            ]);
        }

        return response()->json(['success' => true, 'message' => 'Ditambahkan ke keranjang', 'data' => $cartItem]);
    }

    public function update(Request $request, $id)
    {
        $request->validate(['qty' => 'required|integer|min:1']);

        $cart     = Cart::where('user_id', $request->user()->id)->firstOrFail();
        $cartItem = CartItem::where('cart_item_id', $id)->where('cart_id', $cart->cart_id)->firstOrFail();
        $product  = Product::find($cartItem->product_id);

        if (!$product || !$product->is_active) {
            $cartItem->delete();
            return response()->json(['success' => false, 'message' => 'Produk tidak lagi tersedia dan telah dihapus dari keranjang'], 400);
        }

        if ($request->qty > $product->stok) {
            return response()->json(['success' => false, 'message' => 'Stok tidak mencukupi'], 400);
        }

        $cartItem->update(['qty' => $request->qty, 'subtotal' => $product->harga * $request->qty]);

        return response()->json(['success' => true, 'message' => 'Keranjang diperbarui', 'data' => $cartItem]);
    }

    public function remove(Request $request, $id)
    {
        $cart     = Cart::where('user_id', $request->user()->id)->firstOrFail();
        $cartItem = CartItem::where('cart_item_id', $id)->where('cart_id', $cart->cart_id)->firstOrFail();
        $cartItem->delete();

        return response()->json(['success' => true, 'message' => 'Item dihapus dari keranjang']);
    }

    public function clear(Request $request)
    {
        $cart = Cart::where('user_id', $request->user()->id)->first();
        if ($cart) CartItem::where('cart_id', $cart->cart_id)->delete();
        return response()->json(['success' => true, 'message' => 'Keranjang dikosongkan']);
    }
}
