package com.quran.sederhana;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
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

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    public static JSONArray CACHE_QURAN;
    private final List<Integer> indeksTampil = new ArrayList<>();
    private SurahAdapter adapter;

    private LinearLayout bannerLanjutBaca;
    private TextView tvInfoLanjutBaca;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        setTitle("Al-Quran Neo");

        Button btnAsmaulHusna = findViewById(R.id.btnAsmaulHusna);
        bannerLanjutBaca = findViewById(R.id.bannerLanjutBaca);
        tvInfoLanjutBaca = findViewById(R.id.tvInfoLanjutBaca);
        EditText etCariSurah = findViewById(R.id.etCariSurah);
        ListView listSurah = findViewById(R.id.listSurah);

        btnAsmaulHusna.setOnClickListener(v -> {
            startActivity(new Intent(MainActivity.this, AsmaulHusnaActivity.class));
        });

        try {
            if (CACHE_QURAN == null) {
                InputStream is = getAssets().open("quran.json");
                byte[] buffer = new byte[is.available()];
                is.read(buffer);
                is.close();
                CACHE_QURAN = new JSONArray(new String(buffer, StandardCharsets.UTF_8));
            }

            filterSurah("");
            adapter = new SurahAdapter();
            listSurah.setAdapter(adapter);

            listSurah.setOnItemClickListener((parent, view, position, id) -> {
                int realIndex = indeksTampil.get(position);
                Intent intent = new Intent(MainActivity.this, SurahActivity.class);
                intent.putExtra("surah_index", realIndex);
                startActivity(intent);
            });

            etCariSurah.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    filterSurah(s.toString());
                    adapter.notifyDataSetChanged();
                }

                @Override
                public void afterTextChanged(Editable s) {}
            });
        } catch (Exception e) {
            Toast.makeText(this, "Gagal memuat data: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        muatTerakhirDibaca();
    }

    private void muatTerakhirDibaca() {
        SharedPreferences prefs = getSharedPreferences("quran_prefs", MODE_PRIVATE);
        int lastSurahIndex = prefs.getInt("last_surah_index", -1);
        int lastAyatIndex = prefs.getInt("last_ayat_index", -1);
        int lastAyatNomor = prefs.getInt("last_ayat_nomor", -1);
        String lastSurahNama = prefs.getString("last_surah_nama", "");

        if (lastSurahIndex >= 0 && lastAyatIndex >= 0) {
            bannerLanjutBaca.setVisibility(View.VISIBLE);
            tvInfoLanjutBaca.setText(lastSurahNama + " • Ayat " + lastAyatNomor);
            bannerLanjutBaca.setOnClickListener(v -> {
                Intent intent = new Intent(MainActivity.this, SurahActivity.class);
                intent.putExtra("surah_index", lastSurahIndex);
                intent.putExtra("target_ayat_index", lastAyatIndex);
                startActivity(intent);
            });
        } else {
            bannerLanjutBaca.setVisibility(View.GONE);
        }
    }

    private void filterSurah(String keyword) {
        indeksTampil.clear();
        if (CACHE_QURAN == null) return;

        String k = normalisasi(keyword);
        for (int i = 0; i < CACHE_QURAN.length(); i++) {
            JSONObject s = CACHE_QURAN.optJSONObject(i);
            if (s == null) continue;

            if (k.isEmpty()) {
                indeksTampil.add(i);
            } else {
                String nomor = String.valueOf(s.optInt("nomor"));
                String nama = normalisasi(s.optString("nama"));
                String arti = normalisasi(s.optString("arti"));
                if (nomor.equals(k) || nama.contains(k) || arti.contains(k)) {
                    indeksTampil.add(i);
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

    private class SurahAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return indeksTampil.size();
        }

        @Override
        public Object getItem(int position) {
            return CACHE_QURAN.optJSONObject(indeksTampil.get(position));
        }

        @Override
        public long getItemId(int position) {
            return indeksTampil.get(position);
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = getLayoutInflater().inflate(R.layout.item_surah, parent, false);
            }

            JSONObject surah = CACHE_QURAN.optJSONObject(indeksTampil.get(position));
            if (surah != null) {
                TextView tvNomor = convertView.findViewById(R.id.tvNomorSurah);
                TextView tvLatin = convertView.findViewById(R.id.tvNamaLatin);
                TextView tvInfo = convertView.findViewById(R.id.tvInfoSurah);
                TextView tvArab = convertView.findViewById(R.id.tvNamaArab);

                int jumlahAyat = surah.optJSONArray("ayat").length();
                tvNomor.setText(String.valueOf(surah.optInt("nomor")));
                tvLatin.setText(surah.optString("nama"));
                tvInfo.setText(surah.optString("arti") + " • " + jumlahAyat + " Ayat");
                tvArab.setText(surah.optString("arab"));
            }
            return convertView;
        }
    }
}
