<?php

namespace App\Http\Controllers;

use App\Models\Notification;
use Illuminate\Http\Request;

class NotificationController extends Controller
{
    public function index(Request $request)
    {
        $notifications = Notification::where('user_id', $request->user()->id)
            ->latest()
            ->paginate(20);

        $unreadCount = Notification::where('user_id', $request->user()->id)
            ->where('status_baca', 'belum')
            ->count();

        return response()->json([
            'success'      => true,
            'data'         => $notifications,
            'unread_count' => $unreadCount,
        ]);
    }

    public function markRead(Request $request, $id)
    {
        Notification::where('notification_id', $id)
            ->where('user_id', $request->user()->id)
            ->update(['status_baca' => 'sudah']);

        return response()->json(['success' => true, 'message' => 'Notifikasi ditandai dibaca']);
    }

    public function markAllRead(Request $request)
    {
        Notification::where('user_id', $request->user()->id)
            ->where('status_baca', 'belum')
            ->update(['status_baca' => 'sudah']);

        return response()->json(['success' => true, 'message' => 'Semua notifikasi ditandai dibaca']);
    }
}
