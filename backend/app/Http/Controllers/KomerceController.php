<?php

namespace App\Http\Controllers;

use App\Services\KomerceService;
use Illuminate\Http\Request;

class KomerceController extends Controller
{
    protected $komerceService;

    public function __construct(KomerceService $komerceService)
    {
        $this->komerceService = $komerceService;
    }

    /**
     * GET /api/shippings/destinations
     */
    public function destinations(Request $request)
    {
        $search = $request->query('search');
        if (empty($search)) {
            return response()->json([
                'success' => true,
                'data' => []
            ]);
        }

        $results = $this->komerceService->searchDestination($search);

        $formatted = [];
        if (is_array($results)) {
            foreach ($results as $item) {
                if (isset($item['id'])) {
                    \App\Models\ShippingDestination::updateOrCreate(
                        ['id' => $item['id']],
                        [
                            'label' => $item['label'] ?? '',
                            'province_name' => $item['province_name'] ?? null,
                            'city_name' => $item['city_name'] ?? null,
                            'district_name' => $item['district_name'] ?? null,
                            'subdistrict_name' => $item['subdistrict_name'] ?? null,
                            'postal_code' => $item['postal_code'] ?? null,
                        ]
                    );
                }

                $formatted[] = [
                    'id' => $item['id'] ?? 0,
                    'label' => $item['label'] ?? '',
                    'province_name' => $item['province_name'] ?? null,
                    'city_name' => $item['city_name'] ?? null,
                    'district_name' => $item['district_name'] ?? null,
                    'subdistrict_name' => $item['subdistrict_name'] ?? null,
                    'postal_code' => $item['postal_code'] ?? null,
                ];
            }
        }

        return response()->json([
            'success' => true,
            'data' => $formatted
        ]);
    }

    /**
     * POST /api/shippings/cost
     */
    public function cost(Request $request)
    {
        $request->validate([
            'origin' => 'required|integer',
            'destination' => 'required|integer',
            'weight' => 'required|integer',
            'courier' => 'required|string',
        ]);

        $results = $this->komerceService->calculateCost(
            $request->origin,
            $request->destination,
            $request->weight,
            $request->courier
        );

        // Komerce API v1 response: flat array of cost objects
        // Each item: { name, code, service, description, cost, etd }
        $formatted = [];
        if (is_array($results)) {
            foreach ($results as $item) {
                $formatted[] = [
                    'service'     => $item['service']     ?? '',
                    'description' => $item['description'] ?? '',
                    'costValue'   => (double) ($item['cost'] ?? 0),
                    'etd'         => $item['etd']         ?? '',
                ];
            }
        }

        return response()->json([
            'success' => true,
            'data' => $formatted
        ]);
    }
}
