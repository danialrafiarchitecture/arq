# ARQ v0.3.0.7 — laporan patch dan QA
Tanggal: 2 November 2026

## Hasil yang diserahkan
APK: ../arq-v0.3.0.7.apk
Version code: 19. Paket aplikasi utama tetap com.ledgerai.personal.
APK belum dipasang ke aplikasi utama di HP; pengujian menggunakan paket terpisah agar catatan pengguna tidak berubah.

## Perubahan aplikasi
- Ask arq. menggunakan model untuk semua permintaan chat, termasuk input singkat. Penghitung dan validator tetap memakai kode aplikasi; tidak ada jalur balasan instan FastCapture di chat produksi.
- Ekstraksi sederhana dibatasi keluarannya dan tidak memakai thinking panjang. Pemilihan skill berdasarkan makna input mempunyai konteks percakapan dan fakta aplikasi; jalur percakapan lama tetap menjadi pemulihan bila hasil terstruktur gagal.
- Koreksi draf mempertahankan identitas dan detail yang tidak diubah. Nilai bawaan yang diulang model tidak otomatis dianggap perubahan.
- Pencarian tidak lagi memakai kata lingkup generik seperti “expenses” sebagai filter nama merchant.
- Perbaikan nominal dengan tanda titik di akhir kalimat, nama merchant literal, prioritas aturan kategori pengguna, dan ejaan cashback.
- Biaya transfer terpisah; biaya pembelian/ongkir harus masuk total pembelian sehingga tidak hilang saat disimpan.
- Draf langsung terlihat dalam bubble chat dengan nominal, akun, kategori, tombol Simpan, dan Sesuaikan. Penyimpanan tetap melalui review.
- Insight mempunyai tujuan berbeda untuk Akun, Anggaran, Tagihan, Pinjaman, Tujuan, Pemasukan, Transaksi, Pengeluaran dan Ikhtisar. Cache menyertakan halaman, data, bahasa, model dan pengaturan.
- Narasi insight diperiksa terhadap bukti nominal/persentase. Kata relatif seperti “besok” yang bertentangan dengan tanggal eksplisit dibuang. Klaim pola rutin dari kurang dari tiga pembelian ditolak pada kartu Transaksi; UI lalu menampilkan ringkasan aplikasi dengan label jelas.
- Pilihan bahasa English/Bahasa Indonesia tersimpan di Pengaturan. Navigasi, form, kartu, label, pengaturan, tanggal dan instruksi jawaban AI mengikuti pilihan; nama akun/merchant dan nilai internal tetap utuh. Riwayat chat lama tidak diterjemahkan ulang.
- Opsi desimal tersimpan di Pengaturan. Ini hanya tampilan; angka penyimpanan, perhitungan, ekspor dan parameter model tetap presisi.
- Label pendek pada tab, dock, tombol simpan, pilihan dan nominal ringkas dijaga satu baris. Paragraf penjelasan/chat tetap dapat membungkus secara alami.

## Referensi Stitch dan animasi
Stitch project arq dibaca sebagai referensi, tanpa mengubah proyek Stitch.
Penerapan utama: Home dengan hero gelombang, metrik 2×2, anggaran dan tujuan vertikal; chat dan review ringkas; gaya kartu/dock/aksen amber.
Gelombang hero, aurora dan respons tekan orb berjalan di aplikasi native. Animasi ambient berhenti ketika halaman tidak aktif dan menghormati pengaturan animasi dimatikan.
Font asli aplikasi tetap dipertahankan. Ini bukan replika identik seluruh 80 layar/varian Stitch; tidak semua menu mendapat rekonstruksi penuh pada patch ini.

## Verifikasi lokal akhir
174 pengujian JVM lulus; 0 kegagalan dan 0 error.
Lint Android: 0 error, 57 warning yang masih perlu dirapikan.
Perakitan APK debug berhasil.
Pemeriksaan tanggal relatif dan klaim rutinitas terakhir diverifikasi dengan uji lokal menggunakan contoh narasi yang benar-benar dihasilkan saat QA. Setelah pemeriksaan klaim rutinitas ditambahkan, model tidak dijalankan ulang di HP; HP sudah dibersihkan.

## QA fisik — Samsung S25 Edge 12 GB
Paket QA: com.ledgerai.personal.benchmark dan com.ledgerai.personal.benchmark.test.
Data pengujian sintetis, bukan catatan utama pengguna.
Model Gemma 4 E2B, GPU, konteks 8192. Setiap permintaan yang diuji mempunyai catatan panggilan model nyata.

Hasil run terakhir:
| Permintaan | Hasil | Durasi |
|---|---|---:|
| Transfer BCA ke ShopeePay 100.000 | Transfer, tujuan dan nominal benar | 9,22 dtk termasuk muat model 3,69 dtk |
| Ubah jadi 125rb | Draf yang sama, tujuan tetap | 2,13 dtk |
| Pengeluaranku minggu ini gimana? | Membaca catatan mingguan, Rp35.000 benar | 6,74 dtk |
| Sarapan Kedai Lembayung 38.750 | Merchant, akun, kategori dan nominal benar | 3,14 dtk |
| Jangan catat; cara melihat tagihan | Membuka Tagihan, tidak membuat transaksi | 1,33 dtk |
| Dapur Awan 48rb + ongkir 7rb, cashback 5% pending | Total Rp55.000, cashback tetap 5% pending | 4,34 dtk |

Run sebelumnya juga memeriksa bahasa Inggris: lima skenario lulus, 1,29–7,18 detik.
Tampilan Home, Transaksi, chat/review dan Pengaturan difoto dalam dua bahasa pada ukuran layar S25 Edge. Bukti PNG ada di folder ini. Nominal tanpa desimal terlihat pada Home.
Tes proses layar mati lulus: tugas selesai, layanan berhenti dan chat tersimpan terenkripsi. Ini tes umur tugas, bukan pengukuran konsumsi baterai jangka panjang.

Tiga narasi insight aktual diperiksa: Pemasukan, Transaksi, Tagihan; hasil mentahnya berbeda sesuai konteks. Ada dua masalah yang ditemukan dari pemeriksaan manusia:
1. “besok” untuk tanggal dua hari mendatang — sudah dikoreksi oleh pemeriksaan tanggal.
2. Dua pembelian dianggap rutinitas — sekarang ditolak oleh pemeriksaan sampel dan memakai ringkasan aplikasi yang berlabel.
Hasil mentah disimpan sebagai bukti, bukan klaim bahwa seluruh kualitas prosa sudah sempurna.

## Pembersihan HP — terverifikasi
Kedua paket QA berhasil dihapus.
Folder Android/data untuk kedua paket sudah tidak ada, sehingga model QA 2,59 GB, cache, data sintetis, JSON dan screenshot QA ikut terhapus.
Daftar paket sesudah pembersihan hanya menunjukkan com.ledgerai.personal.
Aplikasi utama, model milik aplikasi utama, dan catatan utamanya tidak dihapus atau ditimpa.
Tidak ada paket yang dipasang lagi sesudah pembersihan.

## Identitas model
File Gemma sama dengan yang disebut pengguna dari AI Edge Gallery:
gemma-4-E2B-it.litertlm, 2.588.147.712 byte (sekitar 2,6 GB).
SHA-256: 181938105e0eefd105961417e8da75903eacda102c4fce9ce90f50b97139a63c.
Metadata Hugging Face pada revisi ARQ dan revisi katalog Gallery memberikan ukuran/hash yang sama.
Sumber:
- https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm
- https://github.com/google-ai-edge/gallery/blob/main/model_allowlists/1_0_15.json

## Batas yang masih ada
- Ini pengoptimalan aplikasi/prompt/skills/validasi; bobot model tidak dilatih ulang.
- Kelulusan sampel tidak membuktikan semua bahasa, merchant baru, atau perintah berantai pasti benar. Review finansial tetap diperlukan.
- Klaim kualitatif yang belum terjangkau validator masih dapat terlalu menyimpulkan, terutama saat data sedikit. Kartu dapat menampilkan ringkasan non-AI saat model gagal/terlalu panas/dinonaktifkan.
- Kinerja bergantung suhu, panjang percakapan dan jenis permintaan. Angka QA bukan jaminan latensi.
- Pengujian visual dua bahasa dilakukan pada ukuran/font perangkat ini, bukan semua ukuran layar atau pembesaran font.
- Dialog izin/pemilih berkas milik Android mengikuti bahasa sistem Android.
- Tidak ada pengujian foto/audio/import bank baru secara menyeluruh pada sesi ini.

## Berkas pendukung
device-results-final.json: hasil enam input model aktual.
device-results-model-first-en.json: hasil bahasa Inggris.
device-insights-final.json: prosa mentah untuk audit.
qa-ui-*.png: bukti tampilan data sintetis.
source-before/: salinan source sebelum edit.
Script Python dalam folder ini adalah riwayat pengerjaan; jangan dijalankan ulang sebagai installer atau migration.
