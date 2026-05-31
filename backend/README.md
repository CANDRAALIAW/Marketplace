# Earth Petshop - Cara Menjalankan Backend

## Lokasi Backend
```
C:\Users\candraahmadrifansyah\AndroidStudioProjects\EarthPetshop\backend\
```

## Cara Menjalankan Server API

### Opsi 1: Via PHP Built-in Server (Rekomendasi untuk development)
```powershell
cd "C:\Users\candraahmadrifansyah\AndroidStudioProjects\EarthPetshop\backend"
php artisan serve --host=0.0.0.0 --port=8000
```
API dapat diakses di: `http://10.0.2.2:8000/api/` (dari Emulator Android)

### Opsi 2: Via Laragon (Buat symlink)
Buat symlink di folder www Laragon:
```powershell
New-Item -ItemType Junction -Path "C:\laragon\www\earthpetshop-api" -Target "C:\Users\candraahmadrifansyah\AndroidStudioProjects\EarthPetshop\backend"
```
API dapat diakses di: `http://earthpetshop-api.test/api/`

## Kredensial Test
| Email | Password | Role |
|-------|----------|------|
| admin@earthpetshop.com | password123 | Admin |
| jakarta@earthpetshop.com | password123 | Branch |
| bandung@earthpetshop.com | password123 | Branch |
| budi@gmail.com | password123 | Customer |
