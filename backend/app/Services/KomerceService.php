<?php

namespace App\Services;

use Illuminate\Support\Facades\Http;
use Illuminate\Support\Facades\Log;

class KomerceService
{
    protected $apiKey;
    protected $baseUrl;

    public function __construct()
    {
        $this->apiKey  = config('services.komerce.api_key', '2n8DqHE7939162d28bc069683b8h9EvL');
        $this->baseUrl = 'https://rajaongkir.komerce.id/api/v1';
    }

    /**
     * Search destinations in Komerce
     * GET /destination/domestic-destination
     * Auth: header 'key: API_KEY'
     */
    public function searchDestination($search)
    {
        try {
            $response = Http::withoutVerifying()
                ->withHeaders(['key' => $this->apiKey])
                ->get("{$this->baseUrl}/destination/domestic-destination", [
                    'search' => $search,
                    'limit'  => 20,
                ]);

            if ($response->successful()) {
                $body = $response->json();
                // Response: { "meta": {...}, "data": [...] }
                return $body['data'] ?? [];
            }

            Log::error("Komerce searchDestination failed [{$response->status()}]: " . $response->body());
            return [];
        } catch (\Exception $e) {
            Log::error("Komerce searchDestination exception: " . $e->getMessage());
            return [];
        }
    }

    /**
     * Calculate domestic shipping cost
     * POST /calculate/domestic-cost
     * Auth: header 'key: API_KEY'
     * Body: origin, destination, weight (gram), courier
     *
     * Response format (Komerce API v1):
     * {
     *   "meta": { "message": "...", "code": 200, "status": true },
     *   "data": [
     *     { "name": "JNE", "code": "jne", "service": "REG",
     *       "description": "Layanan Reguler", "cost": 15000, "etd": "2-3 Hari" },
     *     ...
     *   ]
     * }
     */
    public function calculateCost($origin, $destination, $weight, $courier)
    {
        try {
            $response = Http::withoutVerifying()
                ->withHeaders([
                    'key'          => $this->apiKey,
                    'Content-Type' => 'application/x-www-form-urlencoded',
                ])
                ->asForm()
                ->post("{$this->baseUrl}/calculate/domestic-cost", [
                    'origin'      => $origin,
                    'destination' => $destination,
                    'weight'      => $weight,  // dalam gram
                    'courier'     => $courier,
                ]);

            if ($response->successful()) {
                $body = $response->json();
                // Response: { "meta": {...}, "data": [ {...}, ... ] }
                return $body['data'] ?? [];
            }

            Log::error("Komerce calculateCost failed [{$response->status()}]: " . $response->body());
            return [];
        } catch (\Exception $e) {
            Log::error("Komerce calculateCost exception: " . $e->getMessage());
            return [];
        }
    }
}
