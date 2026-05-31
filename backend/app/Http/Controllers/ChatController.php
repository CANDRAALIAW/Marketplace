<?php

namespace App\Http\Controllers;

use App\Models\Message;
use App\Models\User;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Auth;
use App\Helpers\FcmHelper;

class ChatController extends Controller
{
    // Mengambil daftar kontak chat
    public function index()
    {
        $user = Auth::user();

        // Ambil semua user_id yang pernah berinteraksi dalam chat
        $contactIds = Message::where('sender_id', $user->id)
            ->pluck('receiver_id')
            ->merge(Message::where('receiver_id', $user->id)->pluck('sender_id'))
            ->unique()
            ->values();

        // Tentukan filter role untuk lawan bicara
        $partnerRole = ($user->role === 'customer') ? 'branch' : 'customer';

        $contacts = User::whereIn('id', $contactIds)
            ->where('role', $partnerRole)
            ->with('branch')
            ->get();

        $formattedContacts = $contacts->map(function ($contact) use ($user) {
            $lastMessage = Message::where(function ($q) use ($user, $contact) {
                $q->where('sender_id', $user->id)->where('receiver_id', $contact->id);
            })->orWhere(function ($q) use ($user, $contact) {
                $q->where('sender_id', $contact->id)->where('receiver_id', $user->id);
            })->orderBy('created_at', 'desc')->first();

            $unreadCount = Message::where('sender_id', $contact->id)
                ->where('receiver_id', $user->id)
                ->where('is_read', false)
                ->count();

            // Untuk branch admin, tampilkan nama & logo cabang
            $displayName = $contact->nama;
            $avatarUrl = null;
            if ($contact->role === 'branch' && $contact->branch) {
                $displayName = $contact->branch->nama_branch;
                $avatarUrl = $contact->branch->logo;
            }

            return [
                'id'                => $contact->id,
                'name'              => $displayName,
                'avatar_url'        => $avatarUrl,
                'last_message'      => $lastMessage ? $lastMessage->message : null,
                'last_message_time' => $lastMessage ? $lastMessage->created_at->toIso8601String() : null,
                'unread_count'      => $unreadCount,
            ];
        })->sortByDesc('last_message_time')->values();

        return response()->json(['success' => true, 'data' => $formattedContacts]);
    }

    // Mengambil percakapan dengan user tertentu
    public function show($userId)
    {
        $user = Auth::user();

        $messages = Message::where(function ($q) use ($user, $userId) {
                $q->where('sender_id', $user->id)->where('receiver_id', $userId);
            })
            ->orWhere(function ($q) use ($user, $userId) {
                $q->where('sender_id', $userId)->where('receiver_id', $user->id);
            })
            ->orderBy('created_at', 'asc')
            ->get();

        return response()->json(['success' => true, 'data' => $messages]);
    }

    // Mengirim pesan baru
    public function store(Request $request)
    {
        $request->validate([
            'receiver_id' => 'required|exists:users,id',
            'message'     => 'required|string',
        ]);

        $user = Auth::user();

        $message = Message::create([
            'sender_id'   => $user->id,
            'receiver_id' => $request->receiver_id,
            'message'     => $request->message,
            'is_read'     => false,
        ]);

        // Trigger FCM notification
        $receiver = User::find($request->receiver_id);
        if ($receiver && $receiver->fcm_token) {
            $senderName = $user->nama;
            if ($user->role === 'branch' && $user->branch) {
                $senderName = $user->branch->nama_branch;
            }
            FcmHelper::sendToUser(
                $receiver->fcm_token,
                'Pesan Baru dari ' . $senderName,
                $request->message,
                ['type' => 'chat_message', 'sender_id' => (string) $user->id]
            );
        }

        return response()->json(['success' => true, 'data' => $message]);
    }

    // Menandai pesan sebagai terbaca
    public function markAsRead($senderId)
    {
        $user = Auth::user();

        Message::where('sender_id', $senderId)
            ->where('receiver_id', $user->id)
            ->where('is_read', false)
            ->update(['is_read' => true]);

        return response()->json(['success' => true]);
    }
}
