<?php

namespace App\Http\Controllers;

use App\Models\Wishlist;
use App\Models\WishlistItem;
use App\Models\Product;
use Illuminate\Http\Request;

class WishlistController extends Controller
{
    public function index(Request $request)
    {
        $wishlist = Wishlist::firstOrCreate(['user_id' => $request->user()->id]);

        $items = WishlistItem::where('wishlist_id', $wishlist->wishlist_id)
            ->with('product:product_id,nama_product,harga,gambar,stok,rating_avg,branch_id')
            ->with('product.branch:branch_id,nama_branch')
            ->latest()
            ->get();

        return response()->json(['success' => true, 'data' => $items]);
    }

    public function toggle(Request $request)
    {
        $request->validate(['product_id' => 'required|integer|exists:product,product_id']);

        $wishlist = Wishlist::firstOrCreate(['user_id' => $request->user()->id]);
        $existing = WishlistItem::where('wishlist_id', $wishlist->wishlist_id)
            ->where('product_id', $request->product_id)
            ->first();

        if ($existing) {
            $existing->delete();
            return response()->json(['success' => true, 'message' => 'Dihapus dari wishlist', 'in_wishlist' => false]);
        }

        WishlistItem::create([
            'wishlist_id' => $wishlist->wishlist_id,
            'product_id'  => $request->product_id,
        ]);

        return response()->json(['success' => true, 'message' => 'Ditambahkan ke wishlist', 'in_wishlist' => true]);
    }

    public function remove(Request $request, $productId)
    {
        $wishlist = Wishlist::where('user_id', $request->user()->id)->firstOrFail();
        WishlistItem::where('wishlist_id', $wishlist->wishlist_id)
            ->where('product_id', $productId)
            ->delete();

        return response()->json(['success' => true, 'message' => 'Dihapus dari wishlist']);
    }

    public function check(Request $request, $productId)
    {
        $wishlist  = Wishlist::where('user_id', $request->user()->id)->first();
        $inWishlist = false;

        if ($wishlist) {
            $inWishlist = WishlistItem::where('wishlist_id', $wishlist->wishlist_id)
                ->where('product_id', $productId)
                ->exists();
        }

        return response()->json(['success' => true, 'in_wishlist' => $inWishlist]);
    }
}
