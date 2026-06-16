<?php

namespace App\Helpers;

use App\Models\User;
use App\Models\Notification;
use Illuminate\Support\Facades\Http;
use Illuminate\Support\Facades\Log;

class FcmHelper
{
    /**
     * Kirim notifikasi FCM ke user tertentu
     */
    public static function sendToUser(?User $user, string $title, string $body, array $data = []): void
    {
        if (!$user) return;

        // Simpan notifikasi ke database
        Notification::create([
            'user_id'    => $user->id,
            'title'      => $title,
            'pesan'      => $body,
            'type'       => $data['type'] ?? 'general',
            'data'       => $data,
            'status_baca'=> 'belum',
        ]);

        // Kirim FCM push notification jika user punya token
        if ($user->fcm_token) {
            self::sendFcmPush($user->fcm_token, $title, $body, $data);
        }
    }

    /**
     * Kirim push notification via FCM HTTP v1 API
     */
    private static function sendFcmPush(string $token, string $title, string $body, array $data = []): void
    {
        $firebaseCredentials = config('services.firebase.credentials');

        if (!$firebaseCredentials) {
            Log::warning('FCM: Firebase credentials tidak dikonfigurasi');
            return;
        }

        try {
            // Gunakan Firebase Admin SDK atau HTTP v1 API
            $accessToken = self::getAccessToken($firebaseCredentials);

            if (!$accessToken) {
                return;
            }

            $projectId = self::getProjectId($firebaseCredentials);

            $response = Http::withToken($accessToken)
                ->post("https://fcm.googleapis.com/v1/projects/{$projectId}/messages:send", [
                    'message' => [
                        'token'        => $token,
                        'notification' => [
                            'title' => $title,
                            'body'  => $body,
                        ],
                        'data'         => array_map('strval', $data),
                        'android'      => [
                            'priority' => 'high',
                            'notification' => [
                                'channel_id' => 'earthpetshop_channel',
                                'color'      => '#4CAF50',
                                'sound'      => 'default',
                            ],
                        ],
                    ],
                ]);

            if (!$response->successful()) {
                Log::error('FCM send failed: ' . $response->body());
            }
        } catch (\Exception $e) {
            Log::error('FCM Error: ' . $e->getMessage());
        }
    }

    private static function getAccessToken(string $credentialsPath): ?string
    {
        try {
            if (!file_exists($credentialsPath)) return null;

            $credentials = json_decode(file_get_contents($credentialsPath), true);
            $jwt         = self::createJwt($credentials);

            $response = Http::asForm()->post('https://oauth2.googleapis.com/token', [
                'grant_type' => 'urn:ietf:params:oauth:grant-type:jwt-bearer',
                'assertion'  => $jwt,
            ]);

            return $response->json()['access_token'] ?? null;
        } catch (\Exception $e) {
            Log::error('FCM token error: ' . $e->getMessage());
            return null;
        }
    }

    private static function getProjectId(string $credentialsPath): string
    {
        $credentials = json_decode(file_get_contents($credentialsPath), true);
        return $credentials['project_id'] ?? '';
    }

    private static function createJwt(array $credentials): string
    {
        $now    = time();
        $header = rtrim(strtr(base64_encode(json_encode(['alg' => 'RS256', 'typ' => 'JWT'])), '+/', '-_'), '=');
        $payload = rtrim(strtr(base64_encode(json_encode([
            'iss'   => $credentials['client_email'],
            'sub'   => $credentials['client_email'],
            'aud'   => 'https://oauth2.googleapis.com/token',
            'iat'   => $now,
            'exp'   => $now + 3600,
            'scope' => 'https://www.googleapis.com/auth/firebase.messaging',
        ])), '+/', '-_'), '=');

        $signingInput = "{$header}.{$payload}";
        openssl_sign($signingInput, $signature, $credentials['private_key'], 'sha256');

        return "{$signingInput}." . rtrim(strtr(base64_encode($signature), '+/', '-_'), '=');
    }
}
