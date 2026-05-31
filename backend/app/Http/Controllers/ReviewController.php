<?php

namespace App\Http\Controllers;

use App\Models\Review;
use App\Models\Product;
use App\Models\Order;
use Illuminate\Http\Request;

class ReviewController extends Controller
{
    public function store(Request $request)
    {
        $request->validate([
            'product_id' => 'required|integer',
            'order_id'   => 'required|integer',
            'rating'     => 'required|integer|min:1|max:5',
            'komentar'   => 'nullable|string|max:1000',
        ]);

        $user = $request->user();

        // Validasi: pastikan order milik user dan sudah selesai
        $order = Order::where('order_id', $request->order_id)
            ->where('user_id', $user->id)
            ->where('status', 'selesai')
            ->firstOrFail();

        // Cek duplikasi review
        $exists = Review::where('user_id', $user->id)
            ->where('product_id', $request->product_id)
            ->where('order_id', $request->order_id)
            ->exists();

        if ($exists) {
            return response()->json(['success' => false, 'message' => 'Anda sudah memberikan ulasan'], 400);
        }

        $review = Review::create([
            'user_id'    => $user->id,
            'product_id' => $request->product_id,
            'order_id'   => $request->order_id,
            'rating'     => $request->rating,
            'komentar'   => $request->komentar,
        ]);

        // Update rata-rata rating produk
        $avgRating = Review::where('product_id', $request->product_id)->avg('rating');
        Product::where('product_id', $request->product_id)->update(['rating_avg' => round($avgRating, 2)]);

        return response()->json(['success' => true, 'message' => 'Ulasan ditambahkan', 'data' => $review->load('user:id,nama,avatar')], 201);
    }

    public function productReviews(Request $request, $productId)
    {
        $reviews = Review::where('product_id', $productId)
            ->with('user:id,nama,avatar')
            ->latest()
            ->paginate(10);

        $stats = [
            'avg'   => Review::where('product_id', $productId)->avg('rating'),
            'total' => Review::where('product_id', $productId)->count(),
            'per_star' => Review::where('product_id', $productId)
                ->selectRaw('rating, count(*) as count')
                ->groupBy('rating')
                ->pluck('count', 'rating'),
        ];

        return response()->json(['success' => true, 'data' => $reviews, 'stats' => $stats]);
    }
}
