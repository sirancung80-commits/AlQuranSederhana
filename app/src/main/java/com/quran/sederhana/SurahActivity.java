package com.quran.sederhana;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.ColorDrawable;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class SurahActivity extends Activity {

    private JSONArray daftarAyat;
    private AyatAdapter adapter;
    private SharedPreferences prefs;

    private LinearLayout rootSurah;
    private HorizontalScrollView toolbarSurah;
    private ListView listAyat;
    private LinearLayout panelAudio;
    private TextView tvStatusAudio;
    private Button btnModeSuara;
    private Button btnTemaSurah;

    private int surahIndex;
    private int nomorSurah;
    private String namaSurah;
    private int lastSurahIndex;
    private int lastAyatIndex;
    private int temaAktif;

    private float ukuranArab;
    private boolean tampilLatin;
    private boolean tampilTerjemah;

    private int modeSuara = 0;
    private int playingIndex = -1;
    private boolean sedangPutar = false;

    private MediaPlayer mediaPlayer;
    private final List<String> potonganIndo = new ArrayList<>();
    private int indeksPotonganIndo = 0;
    private final Set<String> kunciFavorit = new HashSet<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_surah);

        prefs = getSharedPreferences("quran_prefs", MODE_PRIVATE);
        temaAktif = ThemeHelper.getTema(this);
        ukuranArab = prefs.getFloat("ukuran_arab", 28f);
        tampilLatin = prefs.getBoolean("tampil_latin", true);
        tampilTerjemah = prefs.getBoolean("tampil_terjemah", true);
        modeSuara = prefs.getInt("mode_suara", 0);
        lastSurahIndex = prefs.getInt("last_surah_index", -1);
        lastAyatIndex = prefs.getInt("last_ayat_index", -1);

        surahIndex = getIntent().getIntExtra("surah_index", 0);
        int targetAyatIndex = getIntent().getIntExtra("target_ayat_index", -1);

        rootSurah = findViewById(R.id.rootSurah);
        toolbarSurah = findViewById(R.id.toolbarSurah);
        Button btnKecil = findViewById(R.id.btnKecil);
        Button btnBesar = findViewById(R.id.btnBesar);
        Button btnLatin = findViewById(R.id.btnLatin);
        Button btnTerjemah = findViewById(R.id.btnTerjemah);
        Button btnStopAudio = findViewById(R.id.btnStopAudio);
        btnModeSuara = findViewById(R.id.btnModeSuara);
        btnTemaSurah = findViewById(R.id.btnTemaSurah);
        panelAudio = findViewById(R.id.panelAudio);
        tvStatusAudio = findViewById(R.id.tvStatusAudio);
        listAyat = findViewById(R.id.listAyat);

        btnLatin.setText(tampilLatin ? "Latin: ON" : "Latin: OFF");
        btnTerjemah.setText(tampilTerjemah ? "Arti: ON" : "Arti: OFF");
        perbaruiLabelModeSuara();
        muatDaftarFavorit();

        try {
            JSONArray allSurah = MainActivity.CACHE_QURAN;
            if (allSurah == null) {
                InputStream is = getAssets().open("quran.json");
                byte[] buffer = new byte[is.available()];
                is.read(buffer);
                is.close();
                allSurah = new JSONArray(new String(buffer, StandardCharsets.UTF_8));
                MainActivity.CACHE_QURAN = allSurah;
            }

            JSONObject surah = allSurah.getJSONObject(surahIndex);
            nomorSurah = surah.optInt("nomor", surahIndex + 1);
            namaSurah = surah.optString("nama");
            setTitle(nomorSurah + ". " + namaSurah + " (" + surah.optString("arti") + ")");
            daftarAyat = surah.getJSONArray("ayat");

            // Tambah tombol Surah Berikutnya di bagian paling bawah daftar ayat
            if (surahIndex + 1 < allSurah.length()) {
                JSONObject nextSurah = allSurah.optJSONObject(surahIndex + 1);
                String namaNext = nextSurah != null ? nextSurah.optString("nama") : "Berikutnya";

                LinearLayout footer = new LinearLayout(this);
                footer.setOrientation(LinearLayout.VERTICAL);
                footer.setPadding(32, 32, 32, 48);
                footer.setGravity(Gravity.CENTER);

                Button btnNext = new Button(this);
                btnNext.setText("Surah Berikutnya: " + namaNext + " ➔");
                btnNext.setOnClickListener(v -> {
                    hentikanAudio();
                    Intent intent = new Intent(SurahActivity.this, SurahActivity.class);
                    intent.putExtra("surah_index", surahIndex + 1);
                    startActivity(intent);
                    finish();
                });
                footer.addView(btnNext);
                listAyat.addFooterView(footer);
            }

            adapter = new AyatAdapter();
            listAyat.setAdapter(adapter);
            terapkanTema();

            if (targetAyatIndex >= 0 && targetAyatIndex < daftarAyat.length()) {
                listAyat.setSelection(targetAyatIndex);
            }

            // Ketuk biasa untuk menandai Terakhir Dibaca
            listAyat.setOnItemClickListener((parent, view, position, id) -> {
                if (position < 0 || position >= daftarAyat.length()) return;
                tandaiTerakhirDibaca(position);
            });

            // Tekan tahan (Long Press) untuk Salin, Bagikan, atau Favorit
            listAyat.setOnItemLongClickListener((parent, view, position, id) -> {
                if (position < 0 || position >= daftarAyat.length()) return false;
                tampilkanMenuAyat(position);
                return true;
            });

            btnKecil.setOnClickListener(v -> {
                if (ukuranArab > 18f) {
                    ukuranArab -= 2f;
                    prefs.edit().putFloat("ukuran_arab", ukuranArab).apply();
                    adapter.notifyDataSetChanged();
                }
            });

            btnBesar.setOnClickListener(v -> {
                if (ukuranArab < 46f) {
                    ukuranArab += 2f;
                    prefs.edit().putFloat("ukuran_arab", ukuranArab).apply();
                    adapter.notifyDataSetChanged();
                }
            });

            btnLatin.setOnClickListener(v -> {
                tampilLatin = !tampilLatin;
                prefs.edit().putBoolean("tampil_latin", tampilLatin).apply();
                btnLatin.setText(tampilLatin ? "Latin: ON" : "Latin: OFF");
                adapter.notifyDataSetChanged();
            });

            btnTerjemah.setOnClickListener(v -> {
                tampilTerjemah = !tampilTerjemah;
                prefs.edit().putBoolean("tampil_terjemah", tampilTerjemah).apply();
                btnTerjemah.setText(tampilTerjemah ? "Arti: ON" : "Arti: OFF");
                adapter.notifyDataSetChanged();
            });

            btnModeSuara.setOnClickListener(v -> {
                modeSuara = (modeSuara + 1) % 3;
                prefs.edit().putInt("mode_suara", modeSuara).apply();
                perbaruiLabelModeSuara();
            });

            btnTemaSurah.setOnClickListener(v -> {
                temaAktif = ThemeHelper.gantiTemaBerikutnya(this);
                terapkanTema();
                adapter.notifyDataSetChanged();
            });

            btnStopAudio.setOnClickListener(v -> hentikanAudio());

        } catch (Exception e) {
            Toast.makeText(this, "Gagal memuat surah: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void terapkanTema() {
        btnTemaSurah.setText(ThemeHelper.namaTema(temaAktif));
        rootSurah.setBackgroundColor(ThemeHelper.bgCard(temaAktif));
        toolbarSurah.setBackgroundColor(ThemeHelper.bgToolbar(temaAktif));
        listAyat.setDivider(new ColorDrawable(ThemeHelper.divider(temaAktif)));
        listAyat.setDividerHeight(1);
    }

    private void tandaiTerakhirDibaca(int position) {
        JSONObject ayat = daftarAyat.optJSONObject(position);
        if (ayat == null) return;
        int nomorAyat = ayat.optInt("nomor");
        lastSurahIndex = surahIndex;
        lastAyatIndex = position;

        prefs.edit()
                .putInt("last_surah_index", surahIndex)
                .putString("last_surah_nama", namaSurah)
                .putInt("last_ayat_index", position)
                .putInt("last_ayat_nomor", nomorAyat)
                .apply();

        adapter.notifyDataSetChanged();
        Toast.makeText(this, "Ditandai terakhir dibaca: Ayat " + nomorAyat, Toast.LENGTH_SHORT).show();
    }

    private void tampilkanMenuAyat(int position) {
        JSONObject ayat = daftarAyat.optJSONObject(position);
        if (ayat == null) return;

        int nomorAyat = ayat.optInt("nomor");
        String arab = ayat.optString("arab");
        String terjemah = ayat.optString("terjemah");
        String key = surahIndex + ":" + position;
        boolean sudahFavorit = kunciFavorit.contains(key);

        String teksLengkap = arab + "\n\n\"" + terjemah + "\"\n(QS. " + namaSurah + ": " + nomorAyat + ")";

        String[] opsi = {
                sudahFavorit ? "Hapus dari Ayat Favorit" : "★ Simpan ke Ayat Favorit",
                "Salin Teks Arab & Terjemahan",
                "Bagikan Ayat (WhatsApp / Lainnya)",
                "Tandai Terakhir Dibaca"
        };

        new AlertDialog.Builder(this)
                .setTitle("QS. " + namaSurah + " • Ayat " + nomorAyat)
                .setItems(opsi, (dialog, which) -> {
                    if (which == 0) {
                        toggleFavorit(surahIndex, position, namaSurah, nomorAyat, terjemah);
                    } else if (which == 1) {
                        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                        if (cm != null) {
                            cm.setPrimaryClip(ClipData.newPlainText("Ayat Al-Quran", teksLengkap));
                            Toast.makeText(this, "Ayat disalin ke papan klip", Toast.LENGTH_SHORT).show();
                        }
                    } else if (which == 2) {
                        Intent share = new Intent(Intent.ACTION_SEND);
                        share.setType("text/plain");
                        share.putExtra(Intent.EXTRA_TEXT, teksLengkap);
                        startActivity(Intent.createChooser(share, "Bagikan ayat via"));
                    } else if (which == 3) {
                        tandaiTerakhirDibaca(position);
                    }
                })
                .show();
    }

    private void muatDaftarFavorit() {
        kunciFavorit.clear();
        try {
            JSONArray arr = new JSONArray(prefs.getString("bookmarks_json", "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) {
                    kunciFavorit.add(o.optInt("surah_index") + ":" + o.optInt("ayat_index"));
                }
            }
        } catch (Exception ignored) {}
    }

    private void toggleFavorit(int sIdx, int aIdx, String sNama, int aNomor, String terjemah) {
        try {
            JSONArray arr = new JSONArray(prefs.getString("bookmarks_json", "[]"));
            JSONArray baru = new JSONArray();
            String targetKey = sIdx + ":" + aIdx;
            boolean dihapus = false;

            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String k = o.optInt("surah_index") + ":" + o.optInt("ayat_index");
                if (k.equals(targetKey)) {
                    dihapus = true;
                } else {
                    baru.put(o);
                }
            }

            if (!dihapus) {
                JSONObject itemBaru = new JSONObject();
                itemBaru.put("surah_index", sIdx);
                itemBaru.put("ayat_index", aIdx);
                itemBaru.put("surah_nama", sNama);
                itemBaru.put("ayat_nomor", aNomor);
                itemBaru.put("terjemah", terjemah);
                baru.put(itemBaru);
                Toast.makeText(this, "Disimpan ke Ayat Favorit", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Dihapus dari Ayat Favorit", Toast.LENGTH_SHORT).show();
            }

            prefs.edit().putString("bookmarks_json", baru.toString()).apply();
            muatDaftarFavorit();
            adapter.notifyDataSetChanged();
        } catch (Exception ignored) {}
    }

    private void perbaruiLabelModeSuara() {
        if (modeSuara == 0) {
            btnModeSuara.setText("Arab+Indo");
        } else if (modeSuara == 1) {
            btnModeSuara.setText("Arab Saja");
        } else {
            btnModeSuara.setText("Indo Saja");
        }
    }

    private void mulaiPutarAyat(int index) {
        if (daftarAyat == null || index < 0 || index >= daftarAyat.length()) {
            hentikanAudio();
            Toast.makeText(this, "Selesai membaca surah " + namaSurah, Toast.LENGTH_SHORT).show();
            return;
        }

        hentikanMediaPlayerSaja();
        potonganIndo.clear();
        indeksPotonganIndo = 0;

        sedangPutar = true;
        playingIndex = index;
        panelAudio.setVisibility(View.VISIBLE);
        adapter.notifyDataSetChanged();
        listAyat.smoothScrollToPosition(index);

        JSONObject ayat = daftarAyat.optJSONObject(index);
        if (ayat == null) {
            hentikanAudio();
            return;
        }

        int nomorAyat = ayat.optInt("nomor", index + 1);
        String teksIndo = ayat.optString("terjemah", "");

        if (modeSuara == 2) {
            mulaiStreamingIndo(nomorAyat, teksIndo);
        } else {
            putarAudioArab(nomorAyat, teksIndo);
        }
    }

    private void putarAudioArab(int nomorAyat, String teksIndo) {
        tvStatusAudio.setText("Memuat suara Arab • Ayat " + nomorAyat + "...");
        String url = String.format(Locale.US, "https://everyayah.com/data/Alafasy_128kbps/%03d%03d.mp3", nomorSurah, nomorAyat);

        try {
            mediaPlayer = new MediaPlayer();
            mediaPlayer.setAudioAttributes(new AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build());
            mediaPlayer.setDataSource(url);
            mediaPlayer.setOnPreparedListener(mp -> {
                if (!sedangPutar) return;
                tvStatusAudio.setText("Suara Arab • Ayat " + nomorAyat);
                mp.start();
            });
            mediaPlayer.setOnCompletionListener(mp -> {
                if (!sedangPutar) return;
                if (modeSuara == 0) {
                    mulaiStreamingIndo(nomorAyat, teksIndo);
                } else {
                    lanjutAyatBerikutnya();
                }
            });
            mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                if (sedangPutar) {
                    Toast.makeText(this, "Gagal memuat audio Arab (cek internet)", Toast.LENGTH_SHORT).show();
                    hentikanAudio();
                }
                return true;
            });
            mediaPlayer.prepareAsync();
        } catch (Exception e) {
            hentikanAudio();
        }
    }

    private void mulaiStreamingIndo(int nomorAyat, String teksIndo) {
        potonganIndo.clear();
        potonganIndo.addAll(pecahTeksIndo(teksIndo));
        indeksPotonganIndo = 0;

        if (potonganIndo.isEmpty()) {
            lanjutAyatBerikutnya();
            return;
        }
        putarPotonganIndoBerikutnya(nomorAyat);
    }

    private void putarPotonganIndoBerikutnya(int nomorAyat) {
        if (!sedangPutar) return;
        if (indeksPotonganIndo >= potonganIndo.size()) {
            lanjutAyatBerikutnya();
            return;
        }

        String teksBagian = potonganIndo.get(indeksPotonganIndo);
        indeksPotonganIndo++;

        hentikanMediaPlayerSaja();
        tvStatusAudio.setText("Memuat suara Indonesia • Ayat " + nomorAyat + "...");

        try {
            String encoded = URLEncoder.encode(teksBagian, "UTF-8");
            String url = "https://translate.google.com/translate_tts?ie=UTF-8&client=tw-ob&tl=id&q=" + encoded;

            Map<String, String> headers = new HashMap<>();
            headers.put("User-Agent", "Mozilla/5.0 (Linux; Android 11) AppleWebKit/537.36");

            mediaPlayer = new MediaPlayer();
            mediaPlayer.setAudioAttributes(new AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build());
            mediaPlayer.setDataSource(this, Uri.parse(url), headers);
            mediaPlayer.setOnPreparedListener(mp -> {
                if (!sedangPutar) return;
                tvStatusAudio.setText("Suara Indonesia • Ayat " + nomorAyat);
                mp.start();
            });
            mediaPlayer.setOnCompletionListener(mp -> {
                if (!sedangPutar) return;
                putarPotonganIndoBerikutnya(nomorAyat);
            });
            mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                if (sedangPutar) {
                    Toast.makeText(this, "Gagal memuat suara Indonesia (cek internet)", Toast.LENGTH_SHORT).show();
                    hentikanAudio();
                }
                return true;
            });
            mediaPlayer.prepareAsync();
        } catch (Exception e) {
            hentikanAudio();
        }
    }

    private List<String> pecahTeksIndo(String teks) {
        List<String> hasil = new ArrayList<>();
        if (teks == null) return hasil;

        String sisa = teks.trim();
        int batas = 170;

        while (sisa.length() > batas) {
            int potong = -1;
            String[] pemisah = {". ", ", ", "; ", ": ", " "};
            for (String p : pemisah) {
                int idx = sisa.lastIndexOf(p, batas);
                if (idx > 40) {
                    potong = idx + p.length();
                    break;
                }
            }
            if (potong == -1) potong = batas;
            hasil.add(sisa.substring(0, potong).trim());
            sisa = sisa.substring(potong).trim();
        }

        if (!sisa.isEmpty()) hasil.add(sisa);
        return hasil;
    }

    private void lanjutAyatBerikutnya() {
        if (!sedangPutar) return;
        mulaiPutarAyat(playingIndex + 1);
    }

    private void hentikanMediaPlayerSaja() {
        if (mediaPlayer != null) {
            try {
                if (mediaPlayer.isPlaying()) mediaPlayer.stop();
                mediaPlayer.reset();
                mediaPlayer.release();
            } catch (Exception ignored) {}
            mediaPlayer = null;
        }
    }

    private void hentikanAudio() {
        sedangPutar = false;
        playingIndex = -1;
        potonganIndo.clear();
        indeksPotonganIndo = 0;
        hentikanMediaPlayerSaja();

        if (panelAudio != null) panelAudio.setVisibility(View.GONE);
        if (adapter != null) adapter.notifyDataSetChanged();
    }

    @Override
    protected void onDestroy() {
        hentikanAudio();
        super.onDestroy();
    }

    private class AyatAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return daftarAyat != null ? daftarAyat.length() : 0;
        }

        @Override
        public Object getItem(int position) {
            return daftarAyat.optJSONObject(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = getLayoutInflater().inflate(R.layout.item_ayat, parent, false);
            }

            JSONObject ayat = daftarAyat.optJSONObject(position);
            if (ayat != null) {
                LinearLayout container = convertView.findViewById(R.id.containerAyat);
                TextView tvNomor = convertView.findViewById(R.id.tvNomorAyat);
                Button btnPutar = convertView.findViewById(R.id.btnPutarAyat);
                TextView tvArab = convertView.findViewById(R.id.tvTeksArab);
                TextView tvLatin = convertView.findViewById(R.id.tvLatinAyat);
                TextView tvTerjemah = convertView.findViewById(R.id.tvTerjemahan);

                int nomorAyat = ayat.optInt("nomor");
                boolean isPlaying = (position == playingIndex);
                boolean isLastRead = (surahIndex == lastSurahIndex && position == lastAyatIndex);
                boolean isFav = kunciFavorit.contains(surahIndex + ":" + position);

                String labelAyat = "Ayat " + nomorAyat + (isFav ? "  ★" : "");
                if (isPlaying) {
                    container.setBackgroundColor(ThemeHelper.bgPlaying(temaAktif));
                    tvNomor.setText(labelAyat + "  •  Sedang diputar");
                    btnPutar.setText("⏹ Stop");
                } else if (isLastRead) {
                    container.setBackgroundColor(ThemeHelper.bgHighlight(temaAktif));
                    tvNomor.setText(labelAyat + "  •  Terakhir dibaca");
                    btnPutar.setText("▶ Putar");
                } else {
                    container.setBackgroundColor(ThemeHelper.bgCard(temaAktif));
                    tvNomor.setText(labelAyat);
                    btnPutar.setText("▶ Putar");
                }

                tvNomor.setTextColor(ThemeHelper.aksenHijau(temaAktif));
                tvArab.setTypeface(ThemeHelper.getFontMushaf(SurahActivity.this));
                tvArab.setTextColor(ThemeHelper.teksArab(temaAktif));
                tvArab.setText(ayat.optString("arab"));
                tvArab.setTextSize(TypedValue.COMPLEX_UNIT_SP, ukuranArab);

                String teksLatin = ayat.optString("latin", "");
                if (tampilLatin && !teksLatin.isEmpty()) {
                    tvLatin.setVisibility(View.VISIBLE);
                    tvLatin.setTextColor(ThemeHelper.aksenHijau(temaAktif));
                    tvLatin.setText(teksLatin);
                } else {
                    tvLatin.setVisibility(View.GONE);
                }

                tvTerjemah.setTextColor(ThemeHelper.teksSekunder(temaAktif));
                tvTerjemah.setText(ayat.optString("terjemah"));
                tvTerjemah.setVisibility(tampilTerjemah ? View.VISIBLE : View.GONE);

                btnPutar.setOnClickListener(v -> {
                    if (position == playingIndex) {
                        hentikanAudio();
                    } else {
                        mulaiPutarAyat(position);
                    }
                });
            }
            return convertView;
        }
    }
}
