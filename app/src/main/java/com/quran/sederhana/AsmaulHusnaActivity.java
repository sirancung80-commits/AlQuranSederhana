package com.quran.sederhana;

import android.app.Activity;
import android.graphics.Color;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class AsmaulHusnaActivity extends Activity {

    private static class ItemAsmaul {
        final int nomor;
        final String arab;
        final String latin;
        final String arti;

        ItemAsmaul(int nomor, String arab, String latin, String arti) {
            this.nomor = nomor;
            this.arab = arab;
            this.latin = latin;
            this.arti = arti;
        }
    }

    private final List<ItemAsmaul> semuaData = new ArrayList<>();
    private final List<ItemAsmaul> dataTampil = new ArrayList<>();
    private AsmaulAdapter adapter;
    private MediaPlayer mediaPlayer;
    private int playingNomor = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_asmaul_husna);
        setTitle("99 Asmaul Husna");

        isiDataAsmaulHusna();
        dataTampil.addAll(semuaData);

        EditText etCari = findViewById(R.id.etCariAsmaul);
        ListView listAsmaul = findViewById(R.id.listAsmaul);

        adapter = new AsmaulAdapter();
        listAsmaul.setAdapter(adapter);

        etCari.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterData(s.toString());
                adapter.notifyDataSetChanged();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
    }

    private void filterData(String keyword) {
        dataTampil.clear();
        String k = normalisasi(keyword);
        for (ItemAsmaul item : semuaData) {
            if (k.isEmpty()) {
                dataTampil.add(item);
            } else {
                String no = String.valueOf(item.nomor);
                String latin = normalisasi(item.latin);
                String arti = normalisasi(item.arti);
                if (no.equals(k) || latin.contains(k) || arti.contains(k)) {
                    dataTampil.add(item);
                }
            }
        }
    }

    private String normalisasi(String teks) {
        return teks.toLowerCase(Locale.ROOT)
                .replace("-", "")
                .replace("'", "")
                .replace(" ", "")
                .trim();
    }

    private void putarSuara(ItemAsmaul item) {
        if (playingNomor == item.nomor) {
            hentikanAudio();
            return;
        }

        hentikanAudio();
        playingNomor = item.nomor;
        adapter.notifyDataSetChanged();

        // Putar lafal Arab terlebih dahulu, lalu artinya dalam Bahasa Indonesia
        putarTtsUrl(item.arab, "ar", () -> putarTtsUrl(item.latin + ", " + item.arti, "id", this::hentikanAudio));
    }

    private void putarTtsUrl(String teks, String bahasa, Runnable setelahSelesai) {
        try {
            String encoded = URLEncoder.encode(teks, "UTF-8");
            String url = "https://translate.google.com/translate_tts?ie=UTF-8&client=tw-ob&tl=" + bahasa + "&q=" + encoded;

            Map<String, String> headers = new HashMap<>();
            headers.put("User-Agent", "Mozilla/5.0 (Linux; Android 11) AppleWebKit/537.36");

            mediaPlayer = new MediaPlayer();
            mediaPlayer.setAudioAttributes(new AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build());
            mediaPlayer.setDataSource(this, Uri.parse(url), headers);
            mediaPlayer.setOnPreparedListener(MediaPlayer::start);
            mediaPlayer.setOnCompletionListener(mp -> {
                if (setelahSelesai != null) {
                    setelahSelesai.run();
                }
            });
            mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                Toast.makeText(this, "Gagal memuat suara (cek koneksi internet)", Toast.LENGTH_SHORT).show();
                hentikanAudio();
                return true;
            });
            mediaPlayer.prepareAsync();
        } catch (Exception e) {
            hentikanAudio();
        }
    }

    private void hentikanAudio() {
        playingNomor = -1;
        if (mediaPlayer != null) {
            try {
                if (mediaPlayer.isPlaying()) mediaPlayer.stop();
                mediaPlayer.reset();
                mediaPlayer.release();
            } catch (Exception ignored) {}
            mediaPlayer = null;
        }
        if (adapter != null) {
            adapter.notifyDataSetChanged();
        }
    }

    @Override
    protected void onDestroy() {
        hentikanAudio();
        super.onDestroy();
    }

    private class AsmaulAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return dataTampil.size();
        }

        @Override
        public Object getItem(int position) {
            return dataTampil.get(position);
        }

        @Override
        public long getItemId(int position) {
            return dataTampil.get(position).nomor;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = getLayoutInflater().inflate(R.layout.item_asmaul_husna, parent, false);
            }

            ItemAsmaul item = dataTampil.get(position);
            LinearLayout container = convertView.findViewById(R.id.containerAsmaul);
            TextView tvNomor = convertView.findViewById(R.id.tvNomorAsmaul);
            TextView tvLatin = convertView.findViewById(R.id.tvLatinAsmaul);
            TextView tvArti = convertView.findViewById(R.id.tvArtiAsmaul);
            TextView tvArab = convertView.findViewById(R.id.tvArabAsmaul);
            Button btnSuara = convertView.findViewById(R.id.btnSuaraAsmaul);

            boolean isPlaying = (item.nomor == playingNomor);
            container.setBackgroundColor(isPlaying ? Color.parseColor("#FFF9C4") : Color.WHITE);
            btnSuara.setText(isPlaying ? "⏹ Stop" : "▶ Suara");

            tvNomor.setText(String.valueOf(item.nomor));
            tvLatin.setText(item.latin);
            tvArti.setText(item.arti);
            tvArab.setText(item.arab);

            btnSuara.setOnClickListener(v -> putarSuara(item));
            return convertView;
        }
    }

    private void t(int no, String arab, String latin, String arti) {
        semuaData.add(new ItemAsmaul(no, arab, latin, arti));
    }

    private void isiDataAsmaulHusna() {
        t(1, "الرَّحْمٰنُ", "Ar-Rahman", "Yang Maha Pengasih");
        t(2, "الرَّحِيْمُ", "Ar-Rahim", "Yang Maha Penyayang");
        t(3, "الْمَلِكُ", "Al-Malik", "Yang Maha Merajai");
        t(4, "الْقُدُّوْسُ", "Al-Quddus", "Yang Maha Suci");
        t(5, "السَّلَامُ", "As-Salam", "Yang Maha Memberi Kesejahteraan");
        t(6, "الْمُؤْمِنُ", "Al-Mu'min", "Yang Maha Memberi Keamanan");
        t(7, "الْمُهَيْمِنُ", "Al-Muhaimin", "Yang Maha Mengatur dan Memelihara");
        t(8, "الْعَزِيْزُ", "Al-Aziz", "Yang Maha Perkasa");
        t(9, "الْجَبَّارُ", "Al-Jabbar", "Yang Memiliki Mutlak Kegagahan");
        t(10, "الْمُتَكَبِّرُ", "Al-Mutakabbir", "Yang Maha Megah");
        t(11, "الْخَالِقُ", "Al-Khaliq", "Yang Maha Pencipta");
        t(12, "الْبَارِئُ", "Al-Bari'", "Yang Maha Melepaskan dan Membentuk");
        t(13, "الْمُصَوِّرُ", "Al-Mushawwir", "Yang Maha Membentuk Rupa");
        t(14, "الْغَفَّارُ", "Al-Ghaffar", "Yang Maha Pengampun");
        t(15, "الْقَهَّارُ", "Al-Qahhar", "Yang Maha Menundukkan");
        t(16, "الْوَهَّابُ", "Al-Wahhab", "Yang Maha Pemberi Karunia");
        t(17, "الرَّزَّاقُ", "Ar-Razzaq", "Yang Maha Pemberi Rezeki");
        t(18, "الْفَتَّاحُ", "Al-Fattah", "Yang Maha Pembuka Rahmat");
        t(19, "الْعَلِيْمُ", "Al-'Alim", "Yang Maha Mengetahui");
        t(20, "الْقَابِضُ", "Al-Qabidh", "Yang Maha Menyempitkan");
        t(21, "الْبَاسِطُ", "Al-Basith", "Yang Maha Melapangkan");
        t(22, "الْخَافِضُ", "Al-Khafidh", "Yang Maha Merendahkan");
        t(23, "الرَّافِعُ", "Ar-Rafi'", "Yang Maha Meninggikan");
        t(24, "الْمُعِزُّ", "Al-Mu'izz", "Yang Maha Memuliakan");
        t(25, "الْمُذِلُّ", "Al-Mudzill", "Yang Maha Menghinakan");
        t(26, "السَّمِيْعُ", "As-Sami'", "Yang Maha Mendengar");
        t(27, "الْبَصِيْرُ", "Al-Bashir", "Yang Maha Melihat");
        t(28, "الْحَكَمُ", "Al-Hakam", "Yang Maha Menetapkan Hukum");
        t(29, "الْعَدْلُ", "Al-'Adl", "Yang Maha Adil");
        t(30, "اللَّطِيْفُ", "Al-Lathif", "Yang Maha Lembut");
        t(31, "الْخَبِيْرُ", "Al-Khabir", "Yang Maha Mengenal dan Waspada");
        t(32, "الْحَلِيْمُ", "Al-Halim", "Yang Maha Penyantun");
        t(33, "الْعَظِيْمُ", "Al-'Azhim", "Yang Maha Agung");
        t(34, "الْغَفُوْرُ", "Al-Ghafur", "Yang Maha Pengampun");
        t(35, "الشَّكُوْرُ", "Asy-Syakur", "Yang Maha Menghargai");
        t(36, "الْعَلِيُّ", "Al-'Aliyy", "Yang Maha Tinggi");
        t(37, "الْكَبِيْرُ", "Al-Kabir", "Yang Maha Besar");
        t(38, "الْحَفِيْظُ", "Al-Hafizh", "Yang Maha Memelihara");
        t(39, "الْمُقِيْتُ", "Al-Muqit", "Yang Maha Pemberi Kecukupan");
        t(40, "الْحَسِيْبُ", "Al-Hasib", "Yang Maha Membuat Perhitungan");
        t(41, "الْجَلِيْلُ", "Al-Jalil", "Yang Maha Luhur");
        t(42, "الْكَرِيْمُ", "Al-Karim", "Yang Maha Pemurah");
        t(43, "الرَّقِيْبُ", "Ar-Raqib", "Yang Maha Mengawasi");
        t(44, "الْمُجِيْبُ", "Al-Mujib", "Yang Maha Mengabulkan");
        t(45, "الْوَاسِعُ", "Al-Wasi'", "Yang Maha Luas");
        t(46, "الْحَكِيْمُ", "Al-Hakim", "Yang Maha Bijaksana");
        t(47, "الْوَدُوْدُ", "Al-Wadud", "Yang Maha Mengasihi");
        t(48, "الْمَجِيْدُ", "Al-Majid", "Yang Maha Mulia");
        t(49, "الْبَاعِثُ", "Al-Ba'its", "Yang Maha Membangkitkan");
        t(50, "الشَّهِيْدُ", "Asy-Syahid", "Yang Maha Menyaksikan");
        t(51, "الْحَقُّ", "Al-Haqq", "Yang Maha Benar");
        t(52, "الْوَكِيْلُ", "Al-Wakil", "Yang Maha Memelihara");
        t(53, "الْقَوِيُّ", "Al-Qawiyyu", "Yang Maha Kuat");
        t(54, "الْمَتِيْنُ", "Al-Matin", "Yang Maha Kokoh");
        t(55, "الْوَلِيُّ", "Al-Waliyy", "Yang Maha Melindungi");
        t(56, "الْحَمِيْدُ", "Al-Hamid", "Yang Maha Terpuji");
        t(57, "الْمُحْصِيْ", "Al-Muhshi", "Yang Maha Menghitung");
        t(58, "الْمُبْدِئُ", "Al-Mubdi'", "Yang Maha Memulai");
        t(59, "الْمُعِيْدُ", "Al-Mu'id", "Yang Maha Mengembalikan Kehidupan");
        t(60, "الْمُحْيِيْ", "Al-Muhyi", "Yang Maha Menghidupkan");
        t(61, "الْمُمِيْتُ", "Al-Mumit", "Yang Maha Mematikan");
        t(62, "الْحَيُّ", "Al-Hayyu", "Yang Maha Hidup");
        t(63, "الْقَيُّوْمُ", "Al-Qayyum", "Yang Maha Mandiri");
        t(64, "الْوَاجِدُ", "Al-Wajid", "Yang Maha Penemu");
        t(65, "الْمَاجِدُ", "Al-Majid", "Yang Maha Mulia");
        t(66, "الْوَاحِدُ", "Al-Wahid", "Yang Maha Tunggal");
        t(67, "الْاَحَدُ", "Al-Ahad", "Yang Maha Esa");
        t(68, "الصَّمَدُ", "Ash-Shamad", "Yang Maha Dibutuhkan dan Tempat Meminta");
        t(69, "الْقَادِرُ", "Al-Qadir", "Yang Maha Menentukan dan Berkuasa");
        t(70, "الْمُقْتَدِرُ", "Al-Muqtadir", "Yang Maha Berkuasa");
        t(71, "الْمُقَدِّمُ", "Al-Muqaddim", "Yang Maha Mendahulukan");
        t(72, "الْمُؤَخِّرُ", "Al-Mu'akhkhir", "Yang Maha Mengakhirkan");
        t(73, "الْاَوَّلُ", "Al-Awwal", "Yang Maha Awal");
        t(74, "الْاٰخِرُ", "Al-Akhir", "Yang Maha Akhir");
        t(75, "الظَّاهِرُ", "Azh-Zhahir", "Yang Maha Nyata");
        t(76, "الْبَاطِنُ", "Al-Bathin", "Yang Maha Ghaib");
        t(77, "الْوَالِيْ", "Al-Wali", "Yang Maha Memerintah");
        t(78, "الْمُتَعَالِيْ", "Al-Muta'ali", "Yang Maha Tinggi");
        t(79, "الْبَرُّ", "Al-Barr", "Yang Maha Penderma dan Maha Baik");
        t(80, "التَّوَّابُ", "At-Tawwab", "Yang Maha Penerima Tobat");
        t(81, "الْمُنْتَقِمُ", "Al-Muntaqim", "Yang Maha Pemberi Balasan");
        t(82, "الْعَفُوُّ", "Al-'Afuww", "Yang Maha Pemaaf");
        t(83, "الرَّؤُوْفُ", "Ar-Ra'uf", "Yang Maha Pengasuh dan Belas Kasih");
        t(84, "مَالِكُ الْمُلْكِ", "Malikul Mulk", "Yang Maha Penguasa Kerajaan");
        t(85, "ذُو الْجَلَالِ وَالْاِكْرَامِ", "Dzul Jalali wal Ikram", "Yang Maha Pemilik Kebesaran dan Kemuliaan");
        t(86, "الْمُقْسِطُ", "Al-Muqsith", "Yang Maha Pemberi Keadilan");
        t(87, "الْجَامِعُ", "Al-Jami'", "Yang Maha Mengumpulkan");
        t(88, "الْغَنِيُّ", "Al-Ghaniyy", "Yang Maha Kaya");
        t(89, "الْمُغْنِيْ", "Al-Mughni", "Yang Maha Pemberi Kekayaan");
        t(90, "الْمَانِعُ", "Al-Mani'", "Yang Maha Mencegah");
        t(91, "الضَّارُّ", "Adh-Dharr", "Yang Maha Penimpa Kemudaratan");
        t(92, "النَّافِعُ", "An-Nafi'", "Yang Maha Memberi Manfaat");
        t(93, "النُّوْرُ", "An-Nur", "Yang Maha Bercahaya");
        t(94, "الْهَادِيْ", "Al-Hadi", "Yang Maha Pemberi Petunjuk");
        t(95, "الْبَدِيْعُ", "Al-Badi'", "Yang Maha Pencipta yang Tiada Bandingannya");
        t(96, "الْبَاقِيْ", "Al-Baqi", "Yang Maha Kekal");
        t(97, "الْوَارِثُ", "Al-Warits", "Yang Maha Pewaris");
        t(98, "الرَّشِيْدُ", "Ar-Rasyid", "Yang Maha Pandai dan Tepat Arah");
        t(99, "الصَّبُوْرُ", "Ash-Shabur", "Yang Maha Sabar");
    }
                                      }
