package com.quran.sederhana;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class SurahActivity extends Activity {

    private JSONArray daftarAyat;
    private AyatAdapter adapter;
    private SharedPreferences prefs;

    private int surahIndex;
    private String namaSurah;
    private int lastSurahIndex;
    private int lastAyatIndex;

    private float ukuranArab;
    private boolean tampilTerjemah;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_surah);

        prefs = getSharedPreferences("quran_prefs", MODE_PRIVATE);
        ukuranArab = prefs.getFloat("ukuran_arab", 26f);
        tampilTerjemah = prefs.getBoolean("tampil_terjemah", true);
        lastSurahIndex = prefs.getInt("last_surah_index", -1);
        lastAyatIndex = prefs.getInt("last_ayat_index", -1);

        surahIndex = getIntent().getIntExtra("surah_index", 0);
        int targetAyatIndex = getIntent().getIntExtra("target_ayat_index", -1);

        Button btnKecil = findViewById(R.id.btnKecil);
        Button btnBesar = findViewById(R.id.btnBesar);
        Button btnTerjemah = findViewById(R.id.btnTerjemah);
        ListView listAyat = findViewById(R.id.listAyat);

        btnTerjemah.setText(tampilTerjemah ? "Terjemah: ON" : "Terjemah: OFF");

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
            namaSurah = surah.optString("nama");
            setTitle(surah.optInt("nomor") + ". " + namaSurah + " (" + surah.optString("arti") + ")");
            daftarAyat = surah.getJSONArray("ayat");

            adapter = new AyatAdapter();
            listAyat.setAdapter(adapter);

            if (targetAyatIndex >= 0 && targetAyatIndex < daftarAyat.length()) {
                listAyat.setSelection(targetAyatIndex);
            }

            // Ketuk ayat untuk menyimpan posisi Terakhir Dibaca
            listAyat.setOnItemClickListener((parent, view, position, id) -> {
                JSONObject ayat = daftarAyat.optJSONObject(position);
                if (ayat != null) {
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
            });

            btnKecil.setOnClickListener(v -> {
                if (ukuranArab > 18f) {
                    ukuranArab -= 2f;
                    prefs.edit().putFloat("ukuran_arab", ukuranArab).apply();
                    adapter.notifyDataSetChanged();
                }
            });

            btnBesar.setOnClickListener(v -> {
                if (ukuranArab < 44f) {
                    ukuranArab += 2f;
                    prefs.edit().putFloat("ukuran_arab", ukuranArab).apply();
                    adapter.notifyDataSetChanged();
                }
            });

            btnTerjemah.setOnClickListener(v -> {
                tampilTerjemah = !tampilTerjemah;
                prefs.edit().putBoolean("tampil_terjemah", tampilTerjemah).apply();
                btnTerjemah.setText(tampilTerjemah ? "Terjemah: ON" : "Terjemah: OFF");
                adapter.notifyDataSetChanged();
            });

        } catch (Exception e) {
            Toast.makeText(this, "Gagal memuat surah: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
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
                TextView tvArab = convertView.findViewById(R.id.tvTeksArab);
                TextView tvTerjemah = convertView.findViewById(R.id.tvTerjemahan);

                int nomorAyat = ayat.optInt("nomor");
                boolean isLastRead = (surahIndex == lastSurahIndex && position == lastAyatIndex);

                container.setBackgroundColor(isLastRead ? Color.parseColor("#E8F5E9") : Color.WHITE);
                tvNomor.setText(isLastRead ? "Ayat " + nomorAyat + "  •  Terakhir dibaca" : "Ayat " + nomorAyat);

                tvArab.setText(ayat.optString("arab"));
                tvArab.setTextSize(TypedValue.COMPLEX_UNIT_SP, ukuranArab);

                tvTerjemah.setText(ayat.optString("terjemah"));
                tvTerjemah.setVisibility(tampilTerjemah ? View.VISIBLE : View.GONE);
            }
            return convertView;
        }
    }
}
