<?php

use Illuminate\Foundation\Application;
use Illuminate\Http\Request;

define('LARAVEL_START', microtime(true));

// Determine if the application is in maintenance mode...
if (file_exists($maintenance = __DIR__.'/../storage/framework/maintenance.php')) {
    require $maintenance;
}

// Register the Composer autoloader...
require __DIR__.'/../vendor/autoload.php';

// Bootstrap Laravel and handle the request...
/** @var Application $app */
$app = require_once __DIR__.'/../bootstrap/app.php';

$request = Request::capture();
$logFile = __DIR__.'/../storage/logs/request_debug.log';
$logData = date('Y-m-d H:i:s') . ' | ' . $request->method() . ' | ' . $request->fullUrl() . PHP_EOL;
$logData .= 'Headers: ' . json_encode($request->headers->all()) . PHP_EOL;
$logData .= 'Data: ' . json_encode($request->except(['password'])) . PHP_EOL . '-------------------------' . PHP_EOL;
file_put_contents($logFile, $logData, FILE_APPEND);

$app->handleRequest($request);
