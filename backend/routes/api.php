<?php

use Illuminate\Http\Request;
use Illuminate\Support\Facades\Route;
use App\Http\Controllers\AuthController;
use App\Http\Controllers\BranchController;
use App\Http\Controllers\CategoryController;
use App\Http\Controllers\ProductController;
use App\Http\Controllers\CartController;
use App\Http\Controllers\OrderController;
use App\Http\Controllers\PaymentController;
use App\Http\Controllers\ReviewController;
use App\Http\Controllers\WishlistController;
use App\Http\Controllers\AdminController;
use App\Http\Controllers\NotificationController;
use App\Http\Controllers\ChatController;
use App\Http\Controllers\KomerceController;

// ============================================================
// PUBLIC ROUTES
// ============================================================

// Auth (rate-limited: max 10 request/menit)
Route::prefix('auth')->middleware('throttle:10,1')->group(function () {
    Route::post('register', [AuthController::class, 'register']);
    Route::post('login', [AuthController::class, 'login']);
    Route::post('branch/register', [BranchController::class, 'registerBranch']);
});

// Webhook Qrisly
Route::post('payments/qrisly-webhook', [PaymentController::class, 'qrislyWebhook']);
Route::get('payments/simulate/{orderCode}', [PaymentController::class, 'simulatePaymentSuccess']);

// Public: Catalog
Route::get('products', [ProductController::class, 'index']);
Route::get('products/featured', [ProductController::class, 'featured']);
Route::get('products/{id}', [ProductController::class, 'show']);
Route::get('products/{id}/reviews', [ReviewController::class, 'productReviews']);

// Public: Branches & Categories
Route::get('branches', [BranchController::class, 'index']);
Route::get('branches/{id}', [BranchController::class, 'show']);
Route::get('categories', [CategoryController::class, 'index']);



// ============================================================
// AUTHENTICATED ROUTES
// ============================================================

Route::middleware('auth:sanctum')->group(function () {

    // Auth
    Route::post('auth/logout', [AuthController::class, 'logout']);
    Route::get('auth/profile', [AuthController::class, 'profile']);
    Route::put('auth/profile', [AuthController::class, 'updateProfile']);
    Route::post('auth/profile', [AuthController::class, 'updateProfile']);
    Route::post('auth/fcm-token', [AuthController::class, 'updateFcmToken']);

    // ==================== CUSTOMER ====================

    // Cart
    Route::prefix('cart')->group(function () {
        Route::get('/', [CartController::class, 'index']);
        Route::post('add', [CartController::class, 'add']);
        Route::put('{id}', [CartController::class, 'update']);
        Route::delete('{id}', [CartController::class, 'remove']);
        Route::delete('/', [CartController::class, 'clear']);
    });

    // Orders
    Route::prefix('orders')->group(function () {
        Route::get('/', [OrderController::class, 'index']);
        Route::get('{id}', [OrderController::class, 'show']);
        Route::post('checkout', [OrderController::class, 'checkout']);
        Route::post('{id}/cancel', [OrderController::class, 'cancel']);
        Route::post('{id}/complete', [OrderController::class, 'complete']);
    });

    // Payment
    Route::prefix('payments')->group(function () {
        Route::post('create', [PaymentController::class, 'create']);
        Route::post('confirm', [PaymentController::class, 'confirm']);
        Route::get('{orderId}/status', [PaymentController::class, 'status']);
    });

    // Shippings (Komerce)
    Route::prefix('shippings')->group(function () {
        Route::get('destinations', [KomerceController::class, 'destinations']);
        Route::post('cost', [KomerceController::class, 'cost']);
    });

    // Wishlist
    Route::prefix('wishlist')->group(function () {
        Route::get('/', [WishlistController::class, 'index']);
        Route::post('toggle', [WishlistController::class, 'toggle']);
        Route::delete('{productId}', [WishlistController::class, 'remove']);
        Route::get('check/{productId}', [WishlistController::class, 'check']);
    });

    // Reviews
    Route::post('reviews', [ReviewController::class, 'store']);

    // Notifications
    Route::prefix('notifications')->group(function () {
        Route::get('/', [NotificationController::class, 'index']);
        Route::put('{id}/read', [NotificationController::class, 'markRead']);
        Route::post('read-all', [NotificationController::class, 'markAllRead']);
    });

    // Chat
    Route::prefix('chats')->group(function () {
        Route::get('/', [ChatController::class, 'index']);
        Route::get('{userId}', [ChatController::class, 'show']);
        Route::post('/', [ChatController::class, 'store']);
        Route::put('{senderId}/read', [ChatController::class, 'markAsRead']);
    });

    // ==================== BRANCH ====================

    Route::prefix('branch')->middleware('role:branch')->group(function () {
        Route::get('dashboard', [BranchController::class, 'dashboard']);
        Route::put('profile', [BranchController::class, 'updateBranch']);

        // Produk cabang
        Route::get('products', [ProductController::class, 'branchProducts']);
        Route::post('products', [ProductController::class, 'store']);
        Route::put('products/{id}', [ProductController::class, 'update']);
        Route::delete('products/{id}', [ProductController::class, 'destroy']);

        // Pesanan cabang
        Route::get('orders', [OrderController::class, 'index']);
        Route::get('orders/{id}', [OrderController::class, 'show']);
        Route::put('orders/{id}/status', [OrderController::class, 'updateStatus']);
    });

    // ==================== ADMIN ====================

    Route::prefix('admin')->middleware('role:admin')->group(function () {
        Route::get('dashboard', [AdminController::class, 'dashboard']);
        Route::get('transactions', [AdminController::class, 'transactions']);
        Route::get('users', [AdminController::class, 'users']);
        Route::post('orders/{id}/confirm-refund', [AdminController::class, 'confirmRefund']);

        // Branch management
        Route::get('branches', [BranchController::class, 'adminIndex']);
        Route::put('branches/{id}/verify', [BranchController::class, 'verify']);
        Route::post('branches', [BranchController::class, 'store']);
        Route::delete('branches/{id}', [BranchController::class, 'destroy']);
    });
});
