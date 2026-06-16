package id.candra.earthpetshop.data.api

import id.candra.earthpetshop.data.model.*
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.*

interface ApiService {

    // ==================== AUTH ====================
    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequest): Response<ApiResponse<AuthData>>

    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): Response<ApiResponse<AuthData>>

    @POST("auth/logout")
    suspend fun logout(): Response<ApiResponse<Any>>

    @GET("auth/profile")
    suspend fun getProfile(): Response<ApiResponse<User>>

    @PUT("auth/profile")
    suspend fun updateProfile(@Body body: Map<String, String>): Response<ApiResponse<User>>

    @Multipart
    @POST("auth/profile")
    suspend fun updateProfileMultipart(
        @Part("nama")                 nama: RequestBody,
        @Part("no_hp")                noHp: RequestBody,
        @Part("no_hp_alternatif")     noHpAlternatif: RequestBody? = null,
        @Part("alamat")               alamat: RequestBody,
        @Part("catatan_pengiriman")   catatanPengiriman: RequestBody? = null,
        @Part("latitude")             latitude: RequestBody? = null,
        @Part("longitude")            longitude: RequestBody? = null,
        @Part("destination_id")       destinationId: RequestBody? = null,
        @Part("jenis_kelamin")        jenisKelamin: RequestBody? = null,
        @Part("tanggal_lahir")        tanggalLahir: RequestBody? = null,
        @Part("nama_jalan")           namaJalan: RequestBody? = null,
        @Part("no_rumah")             noRumah: RequestBody? = null,
        @Part("rt_rw")                rtRw: RequestBody? = null,
        @Part("kelurahan")            kelurahan: RequestBody? = null,
        @Part("kecamatan")            kecamatan: RequestBody? = null,
        @Part("kota")                 kota: RequestBody? = null,
        @Part("provinsi")             provinsi: RequestBody? = null,
        @Part("kode_pos")             kodePos: RequestBody? = null,
        @Part avatar:                 MultipartBody.Part? = null
    ): Response<ApiResponse<User>>

    @POST("auth/fcm-token")
    suspend fun updateFcmToken(@Body body: Map<String, String>): Response<ApiResponse<Any>>

    // ==================== CATEGORIES ====================
    @GET("categories")
    suspend fun getCategories(): Response<ApiResponse<List<Category>>>

    // ==================== PRODUCTS ====================
    @GET("products")
    suspend fun getProducts(
        @Query("search")      search: String? = null,
        @Query("category_id") categoryId: Int? = null,
        @Query("min_price")   minPrice: Double? = null,
        @Query("max_price")   maxPrice: Double? = null,
        @Query("branch_id")   branchId: Int? = null,
        @Query("kota")        kota: String? = null,
        @Query("sort")        sort: String? = null,
        @Query("page")        page: Int = 1,
        @Query("per_page")    perPage: Int = 15
    ): Response<PaginatedResponse<Product>>

    @GET("products/featured")
    suspend fun getFeaturedProducts(): Response<ApiResponse<List<Product>>>

    @GET("products/{id}")
    suspend fun getProduct(@Path("id") id: Int): Response<ApiResponse<Product>>

    @Multipart
    @POST("branch/products")
    suspend fun createProduct(
        @Part("nama_product") namaProduct: RequestBody,
        @Part("harga")        harga: RequestBody,
        @Part("stok")         stok: RequestBody,
        @Part("deskripsi")    deskripsi: RequestBody?,
        @Part("category_id")  categoryId: RequestBody?,
        @Part("berat")        berat: RequestBody?,
        @Part gambar: MultipartBody.Part?
    ): Response<ApiResponse<Product>>

    @PUT("branch/products/{id}")
    suspend fun updateProduct(
        @Path("id") id: Int,
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<ApiResponse<Product>>

    @Multipart
    @POST("branch/products/{id}")
    suspend fun updateProductMultipart(
        @Path("id") id: Int,
        @Part("nama_product") namaProduct: RequestBody,
        @Part("harga")        harga: RequestBody,
        @Part("stok")         stok: RequestBody,
        @Part("deskripsi")    deskripsi: RequestBody?,
        @Part("category_id")  categoryId: RequestBody?,
        @Part("berat")        berat: RequestBody?,
        @Part("_method")      method: RequestBody,
        @Part gambar: MultipartBody.Part?
    ): Response<ApiResponse<Product>>

    @DELETE("branch/products/{id}")
    suspend fun deleteProduct(@Path("id") id: Int): Response<ApiResponse<Any>>

    @GET("branch/products")
    suspend fun getBranchProducts(@Query("page") page: Int = 1): Response<PaginatedResponse<Product>>

    // ==================== BRANCHES ====================
    @GET("branches")
    suspend fun getBranches(
        @Query("kota")   kota: String? = null,
        @Query("search") search: String? = null,
        @Query("page")   page: Int = 1
    ): Response<PaginatedResponse<Branch>>

    @GET("branches/{id}")
    suspend fun getBranch(@Path("id") id: Int): Response<ApiResponse<Branch>>

    @GET("branch/dashboard")
    suspend fun getBranchDashboard(): Response<ApiResponse<BranchDashboard>>

    @PUT("branch/profile")
    suspend fun updateBranchProfile(@Body body: Map<String, String>): Response<ApiResponse<Branch>>

    @GET("admin/branches")
    suspend fun getAdminBranches(@Query("status") status: String? = null): Response<PaginatedResponse<Branch>>

    @PUT("admin/branches/{id}/verify")
    suspend fun verifyBranch(
        @Path("id")  id: Int,
        @Body body:  Map<String, String>
    ): Response<ApiResponse<Branch>>

    @POST("admin/branches")
    suspend fun createBranch(@Body body: Map<String, String>): Response<ApiResponse<Any>>

    @DELETE("admin/branches/{id}")
    suspend fun deleteBranch(@Path("id") id: Int): Response<ApiResponse<Any>>

    // ==================== CART ====================
    @GET("cart")
    suspend fun getCart(): Response<ApiResponse<CartResponse>>

    @POST("cart/add")
    suspend fun addToCart(@Body body: Map<String, Int>): Response<ApiResponse<CartItem>>

    @PUT("cart/{id}")
    suspend fun updateCart(@Path("id") id: Int, @Body body: Map<String, Int>): Response<ApiResponse<CartItem>>

    @DELETE("cart/{id}")
    suspend fun removeFromCart(@Path("id") id: Int): Response<ApiResponse<Any>>

    @DELETE("cart")
    suspend fun clearCart(): Response<ApiResponse<Any>>

    // ==================== ORDERS ====================
    @POST("orders/checkout")
    suspend fun checkout(@Body request: CheckoutRequest): Response<ApiResponse<List<Order>>>

    @GET("orders")
    suspend fun getOrders(
        @Query("status") status: String? = null,
        @Query("page")   page: Int = 1
    ): Response<PaginatedResponse<Order>>

    @GET("orders/{id}")
    suspend fun getOrder(@Path("id") id: Int): Response<ApiResponse<Order>>

    @POST("orders/{id}/cancel")
    suspend fun cancelOrder(@Path("id") id: Int): Response<ApiResponse<Any>>

    @POST("orders/{id}/complete")
    suspend fun completeOrder(@Path("id") id: Int): Response<ApiResponse<Any>>

    @PUT("branch/orders/{id}/status")
    suspend fun updateOrderStatus(
        @Path("id") id: Int,
        @Body body: Map<String, String>
    ): Response<ApiResponse<Order>>

    @GET("branch/orders")
    suspend fun getBranchOrders(
        @Query("status") status: String? = null,
        @Query("page")   page: Int = 1
    ): Response<PaginatedResponse<Order>>

    // ==================== PAYMENT ====================
    @POST("payments/create")
    suspend fun createPayment(@Body body: Map<String, @JvmSuppressWildcards Any>): Response<ApiResponse<PaymentInitData>>

    @Multipart
    @POST("payments/confirm")
    suspend fun confirmPayment(
        @Part("payment_id") paymentId: RequestBody,
        @Part("metode") metode: RequestBody,
        @Part buktiPembayaran: MultipartBody.Part
    ): Response<ApiResponse<Payment>>

    @GET("payments/{orderId}/status")
    suspend fun getPaymentStatus(@Path("orderId") orderId: Int): Response<ApiResponse<Map<String, Any>>>

    // ==================== KOMERCE SHIPPING ====================
    @GET("shippings/destinations")
    suspend fun searchDestinations(@Query("search") search: String): Response<ApiResponse<List<KomerceDestination>>>

    @POST("shippings/cost")
    suspend fun calculateShippingCost(@Body body: ShippingCostRequest): Response<ApiResponse<List<ShippingCostOption>>>



    // ==================== REVIEWS ====================
    @POST("reviews")
    suspend fun addReview(@Body body: Map<String, @JvmSuppressWildcards Any>): Response<ApiResponse<Review>>

    @GET("products/{id}/reviews")
    suspend fun getProductReviews(
        @Path("id") productId: Int,
        @Query("page") page: Int = 1
    ): Response<PaginatedResponse<Review>>

    // ==================== WISHLIST ====================
    @GET("wishlist")
    suspend fun getWishlist(): Response<ApiResponse<List<WishlistItem>>>

    @POST("wishlist/toggle")
    suspend fun toggleWishlist(@Body body: Map<String, Int>): Response<ApiResponse<Any>>

    @GET("wishlist/check/{productId}")
    suspend fun checkWishlist(@Path("productId") productId: Int): Response<ApiResponse<Map<String, Boolean>>>

    // ==================== NOTIFICATIONS ====================
    @GET("notifications")
    suspend fun getNotifications(@Query("page") page: Int = 1): Response<PaginatedResponse<Notification>>

    @PUT("notifications/{id}/read")
    suspend fun markNotificationRead(@Path("id") id: Int): Response<ApiResponse<Any>>

    @POST("notifications/read-all")
    suspend fun markAllRead(): Response<ApiResponse<Any>>

    // ==================== ADMIN ====================
    @GET("admin/dashboard")
    suspend fun getAdminDashboard(
        @Query("filter") filter: String? = null,
        @Query("date")   date: String? = null,
        @Query("month")  month: Int? = null,
        @Query("year")   year: Int? = null
    ): Response<ApiResponse<AdminDashboard>>

    @GET("admin/transactions")
    suspend fun getAdminTransactions(
        @Query("status")    status: String? = null,
        @Query("branch_id") branchId: Int? = null,
        @Query("page")      page: Int = 1
    ): Response<PaginatedResponse<Order>>

    @GET("admin/users")
    suspend fun getAdminUsers(
        @Query("role") role: String? = null,
        @Query("page") page: Int = 1
    ): Response<PaginatedResponse<User>>

    @POST("admin/orders/{id}/confirm-refund")
    suspend fun confirmRefund(@Path("id") id: Int): Response<ApiResponse<Any>>

    // ==================== CHAT ====================
    @GET("chats")
    suspend fun getChats(): Response<ApiResponse<List<ChatContact>>>

    @GET("chats/{userId}")
    suspend fun getChatMessages(@Path("userId") userId: Int): Response<ApiResponse<List<ChatMessage>>>

    @POST("chats")
    suspend fun sendChatMessage(@Body body: Map<String, @JvmSuppressWildcards Any>): Response<ApiResponse<ChatMessage>>

    @PUT("chats/{senderId}/read")
    suspend fun markChatAsRead(@Path("senderId") senderId: Int): Response<ApiResponse<Any>>
}
