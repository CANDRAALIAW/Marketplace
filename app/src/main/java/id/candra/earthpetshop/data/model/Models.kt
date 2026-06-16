package id.candra.earthpetshop.data.model

import com.google.gson.annotations.SerializedName

data class ApiResponse<T>(
    @SerializedName("success") val success: Boolean,
    @SerializedName("message") val message: String? = null,
    @SerializedName("data")    val data: T? = null
)

data class PaginatedResponse<T>(
    @SerializedName("success") val success: Boolean,
    @SerializedName("data")    val data: PaginatedData<T>? = null
)

data class PaginatedData<T>(
    @SerializedName("data")          val items: List<T> = emptyList(),
    @SerializedName("current_page")  val currentPage: Int = 1,
    @SerializedName("last_page")     val lastPage: Int = 1,
    @SerializedName("total")         val total: Int = 0
)

// ==================== AUTH ====================

data class User(
    @SerializedName("id")             val id: Int = 0,
    @SerializedName("nama")           val nama: String = "",
    @SerializedName("email")          val email: String = "",
    @SerializedName("no_hp")          val noHp: String? = null,
    @SerializedName("no_hp_alternatif") val noHpAlternatif: String? = null,
    @SerializedName("jenis_kelamin")  val jenisKelamin: String? = null,
    @SerializedName("tanggal_lahir")  val tanggalLahir: String? = null,
    @SerializedName("alamat")         val alamat: String? = null,
    @SerializedName("catatan_pengiriman") val catatanPengiriman: String? = null,
    @SerializedName("nama_jalan")     val namaJalan: String? = null,
    @SerializedName("no_rumah")       val noRumah: String? = null,
    @SerializedName("rt_rw")          val rtRw: String? = null,
    @SerializedName("kelurahan")      val kelurahan: String? = null,
    @SerializedName("kecamatan")      val kecamatan: String? = null,
    @SerializedName("kota")           val kota: String? = null,
    @SerializedName("provinsi")       val provinsi: String? = null,
    @SerializedName("kode_pos")       val kodePos: String? = null,
    @SerializedName("latitude")       val latitude: Double? = null,
    @SerializedName("longitude")      val longitude: Double? = null,
    @SerializedName("role")           val role: String = "customer",
    @SerializedName("avatar")               val avatar: String? = null,
    @SerializedName("branch")               val branch: Branch? = null,
    @SerializedName("destination_id")       val destinationId: Int? = null,
    @SerializedName("shipping_destination") val shippingDestination: KomerceDestination? = null,
    @SerializedName("orders_count")         val ordersCount: Int = 0,
    @SerializedName("wishlist_count")       val wishlistCount: Int = 0,
    @SerializedName("created_at")           val createdAt: String? = null
)

data class LoginRequest(
    @SerializedName("email")     val email: String,
    @SerializedName("password")  val password: String,
    @SerializedName("fcm_token") val fcmToken: String? = null
)

data class RegisterRequest(
    @SerializedName("nama")               val nama: String,
    @SerializedName("email")              val email: String,
    @SerializedName("password")           val password: String,
    @SerializedName("password_confirmation") val passwordConfirmation: String,
    @SerializedName("no_hp")              val noHp: String? = null
)

data class AuthData(
    @SerializedName("user")  val user: User,
    @SerializedName("token") val token: String
)

// ==================== BRANCH ====================

data class Branch(
    @SerializedName("branch_id")      val branchId: Int = 0,
    @SerializedName("user_id")        val userId: Int? = null,
    @SerializedName("nama_branch")    val namaBranch: String = "",
    @SerializedName("alamat")         val alamat: String? = null,
    @SerializedName("kota")           val kota: String? = null,
    @SerializedName("telepon")        val telepon: String? = null,
    @SerializedName("logo")           val logo: String? = null,
    @SerializedName("deskripsi")      val deskripsi: String? = null,
    @SerializedName("rating_avg")     val ratingAvg: Float = 0f,
    @SerializedName("status")               val status: String = "pending",
    @SerializedName("products")             val products: List<Product>? = null,
    @SerializedName("destination_id")       val destinationId: Int? = null,
    @SerializedName("shipping_destination") val shippingDestination: KomerceDestination? = null
)

// ==================== CATEGORY ====================

data class Category(
    @SerializedName("id")       val id: Int = 0,
    @SerializedName("nama")     val nama: String = "",
    @SerializedName("icon")     val icon: String? = null,
    @SerializedName("parent_id") val parentId: Int? = null
)

// ==================== PRODUCT ====================

data class Product(
    @SerializedName("product_id")   val productId: Int = 0,
    @SerializedName("branch_id")    val branchId: Int = 0,
    @SerializedName("category_id")  val categoryId: Int? = null,
    @SerializedName("nama_product") val namaProduct: String = "",
    @SerializedName("deskripsi")    val deskripsi: String? = null,
    @SerializedName("harga")        val harga: Double = 0.0,
    @SerializedName("stok")         val stok: Int = 0,
    @SerializedName("gambar")       val gambar: String? = null,
    @SerializedName("gambar_list")  val gambarList: List<String>? = null,
    @SerializedName("berat")        val berat: Int = 100,
    @SerializedName("rating_avg")   val ratingAvg: Float = 0f,
    @SerializedName("terjual")      val terjual: Int = 0,
    @SerializedName("is_active")    val isActive: Boolean = true,
    @SerializedName("branch")       val branch: Branch? = null,
    @SerializedName("category")     val category: Category? = null,
    @SerializedName("reviews")      val reviews: List<Review>? = null
)

// ==================== CART ====================

data class CartResponse(
    @SerializedName("cart_id")     val cartId: Int = 0,
    @SerializedName("branches")    val branches: List<CartBranchGroup> = emptyList(),
    @SerializedName("grand_total") val grandTotal: Double = 0.0,
    @SerializedName("item_count")  val itemCount: Int = 0
)

data class CartBranchGroup(
    @SerializedName("branch")       val branch: Branch,
    @SerializedName("items")        val items: List<CartItem>,
    @SerializedName("branch_total") val branchTotal: Double
)

data class CartItem(
    @SerializedName("cart_item_id") val cartItemId: Int = 0,
    @SerializedName("cart_id")      val cartId: Int = 0,
    @SerializedName("product_id")   val productId: Int = 0,
    @SerializedName("branch_id")    val branchId: Int = 0,
    @SerializedName("qty")          val qty: Int = 1,
    @SerializedName("subtotal")     val subtotal: Double = 0.0,
    @SerializedName("product")      val product: Product? = null,
    @SerializedName("branch")       val branch: Branch? = null
)

// ==================== ORDER ====================

data class Order(
    @SerializedName("order_id")          val orderId: Int = 0,
    @SerializedName("user_id")           val userId: Int = 0,
    @SerializedName("branch_id")         val branchId: Int = 0,
    @SerializedName("order_code")        val orderCode: String = "",
    @SerializedName("tanggal_order")     val tanggalOrder: String = "",
    @SerializedName("total_harga")       val totalHarga: Double = 0.0,
    @SerializedName("ongkir")            val ongkir: Double = 0.0,
    @SerializedName("jasa_pengiriman")   val jasaPengiriman: String? = null,
    @SerializedName("status")            val status: String = "pending",
    @SerializedName("alamat_pengiriman") val alamatPengiriman: String = "",
    @SerializedName("catatan")           val catatan: String? = null,
    @SerializedName("branch")            val branch: Branch? = null,
    @SerializedName("user")              val user: User? = null,
    @SerializedName("items")             val items: List<OrderItem>? = null,
    @SerializedName("payment")           val payment: Payment? = null,
    @SerializedName("unread_chats_count") val unreadChatsCount: Int = 0
)

data class OrderItem(
    @SerializedName("order_item_id") val orderItemId: Int = 0,
    @SerializedName("order_id")      val orderId: Int = 0,
    @SerializedName("product_id")    val productId: Int = 0,
    @SerializedName("qty")           val qty: Int = 1,
    @SerializedName("harga_satuan")  val hargaSatuan: Double = 0.0,
    @SerializedName("subtotal")      val subtotal: Double = 0.0,
    @SerializedName("product")       val product: Product? = null
)

data class CheckoutRequest(
    @SerializedName("alamat_pengiriman") val alamatPengiriman: String,
    @SerializedName("catatan")           val catatan: String? = null,
    @SerializedName("jasa_pengiriman")   val jasaPengiriman: String,
    @SerializedName("branch_ids")        val branchIds: List<Int>? = null,
    @SerializedName("ongkir")            val ongkir: Double? = null
)

// ==================== PAYMENT ====================

data class Payment(
    @SerializedName("payment_id")          val paymentId: Int = 0,
    @SerializedName("order_id")            val orderId: Int = 0,
    @SerializedName("metode_pembayaran")   val metodePembayaran: String? = null,
    @SerializedName("jumlah_bayar")        val jumlahBayar: Double = 0.0,
    @SerializedName("status")             val status: String = "pending",
    @SerializedName("transaction_id")      val transactionId: String? = null,
    @SerializedName("payment_url")         val paymentUrl: String? = null,
    @SerializedName("snap_token")          val snapToken: String? = null,
    @SerializedName("bukti_pembayaran")    val buktiPembayaran: String? = null
)

data class PaymentInitData(
    @SerializedName("payment_id")       val paymentId: Int = 0,
    @SerializedName("order_code")       val orderCode: String = "",
    @SerializedName("jumlah_bayar")     val jumlahBayar: Double = 0.0,
    @SerializedName("status")           val status: String = "pending",
    @SerializedName("snap_token")       val snapToken: String? = null,
    @SerializedName("payment_url")      val paymentUrl: String? = null,
    @SerializedName("payment_methods")  val paymentMethods: List<PaymentMethod> = emptyList()
)

data class PaymentMethod(
    @SerializedName("id")   val id: String,
    @SerializedName("name") val name: String,
    @SerializedName("icon") val icon: String? = null
)

// ==================== REVIEW ====================

data class Review(
    @SerializedName("review_id")  val reviewId: Int = 0,
    @SerializedName("user_id")    val userId: Int = 0,
    @SerializedName("product_id") val productId: Int = 0,
    @SerializedName("rating")     val rating: Int = 5,
    @SerializedName("komentar")   val komentar: String? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("user")       val user: User? = null
)

data class ReviewStats(
    @SerializedName("avg")      val avg: Float = 0f,
    @SerializedName("total")    val total: Int = 0,
    @SerializedName("per_star") val perStar: Map<String, Int> = emptyMap()
)

// ==================== WISHLIST ====================

data class WishlistItem(
    @SerializedName("wishlist_item_id") val wishlistItemId: Int = 0,
    @SerializedName("wishlist_id")      val wishlistId: Int = 0,
    @SerializedName("product_id")       val productId: Int = 0,
    @SerializedName("product")          val product: Product? = null
)

// ==================== NOTIFICATION ====================

data class Notification(
    @SerializedName("notification_id") val notificationId: Int = 0,
    @SerializedName("user_id")         val userId: Int = 0,
    @SerializedName("title")           val title: String? = null,
    @SerializedName("pesan")           val pesan: String = "",
    @SerializedName("type")            val type: String? = null,
    @SerializedName("status_baca")     val statusBaca: String = "belum",
    @SerializedName("created_at")      val createdAt: String? = null
)

// ==================== BRANCH DASHBOARD ====================

data class BranchDashboard(
    @SerializedName("total_produk")     val totalProduk: Int = 0,
    @SerializedName("total_pesanan")    val totalPesanan: Int = 0,
    @SerializedName("total_pendapatan") val totalPendapatan: Double = 0.0,
    @SerializedName("pesanan_baru")     val pesananBaru: Int = 0,
    @SerializedName("recent_orders")    val recentOrders: List<Order> = emptyList()
)

// ==================== ADMIN DASHBOARD ====================

data class AdminDashboard(
    @SerializedName("total_transaksi")      val totalTransaksi: Double = 0.0,
    @SerializedName("total_pesanan")        val totalPesanan: Int = 0,
    @SerializedName("total_cabang")         val totalCabang: Int = 0,
    @SerializedName("total_pengguna")       val totalPengguna: Int = 0,
    @SerializedName("total_produk")         val totalProduk: Int = 0,
    @SerializedName("cabang_aktif")         val cabangAktif: Int = 0,
    @SerializedName("cabang_pending")       val cabangPending: Int = 0,
    @SerializedName("pesanan_hari_ini")     val pesananHariIni: Int = 0,
    @SerializedName("pendapatan_bulan_ini") val pendapatanBulanIni: Double = 0.0,
    @SerializedName("weekly_revenue")       val weeklyRevenue: List<RevenuePoint> = emptyList(),
    @SerializedName("top_branches")         val topBranches: List<Branch> = emptyList(),
    @SerializedName("period_revenue")       val periodRevenue: Double = 0.0,
    @SerializedName("period_completed")     val periodCompleted: Int = 0,
    @SerializedName("period_cancelled")     val periodCancelled: Int = 0,
    @SerializedName("period_label")         val periodLabel: String = "",
    @SerializedName("branch_revenues")      val branchRevenues: List<BranchRevenue> = emptyList()
)

data class BranchRevenue(
    @SerializedName("branch_id")   val branchId: Int = 0,
    @SerializedName("nama_branch") val namaBranch: String = "",
    @SerializedName("points")      val points: List<RevenuePoint> = emptyList()
)

data class RevenuePoint(
    @SerializedName("date")  val date: String = "",
    @SerializedName("label") val label: String = "",
    @SerializedName("total") val total: Double = 0.0,
    @SerializedName("count") val count: Int = 0,
    @SerializedName("cancelled") val cancelled: Int = 0
)

// ==================== CHAT ====================

data class ChatContact(
    @SerializedName("id")                val id: Int,
    @SerializedName("name")              val name: String,
    @SerializedName("avatar_url")        val avatarUrl: String?,
    @SerializedName("last_message")      val lastMessage: String?,
    @SerializedName("last_message_time") val lastMessageTime: String?,
    @SerializedName("unread_count")      val unreadCount: Int = 0
)

data class ChatMessage(
    @SerializedName("id")          val id: Int = 0,
    @SerializedName("sender_id")   val senderId: Int = 0,
    @SerializedName("receiver_id") val receiverId: Int = 0,
    @SerializedName("message")     val message: String = "",
    @SerializedName("is_read")     val isRead: Boolean = false,
    @SerializedName("created_at")  val createdAt: String? = null
)

// ==================== KOMERCE SHIPPING ====================
data class KomerceDestination(
    @SerializedName("id")               val id: Int,
    @SerializedName("label")            val label: String,
    @SerializedName("province_name")    val provinceName: String?,
    @SerializedName("city_name")        val cityName: String?,
    @SerializedName("district_name")    val districtName: String?,
    @SerializedName("subdistrict_name") val subdistrictName: String?,
    @SerializedName("postal_code")      val postalCode: String?
)

data class ShippingCostRequest(
    @SerializedName("origin")      val origin: Int,
    @SerializedName("destination") val destination: Int,
    @SerializedName("weight")      val weight: Int,
    @SerializedName("courier")     val courier: String
)

data class ShippingCostOption(
    @SerializedName("service")     val service: String,
    @SerializedName("description") val description: String,
    @SerializedName("costValue")   val costValue: Double,
    @SerializedName("etd")         val etd: String
)

