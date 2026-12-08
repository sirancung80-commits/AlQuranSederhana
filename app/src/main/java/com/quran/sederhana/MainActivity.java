package com.quran.sederhana;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.ColorDrawable;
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

    private static class HasilCari {
        final boolean isAyat;
        final int surahIndex;
        final int ayatIndex;
        final String judul;
        final String subjudul;
        final String kanan;

        HasilCari(boolean isAyat, int surahIndex, int ayatIndex, String judul, String subjudul, String kanan) {
            this.isAyat = isAyat;
            this.surahIndex = surahIndex;
            this.ayatIndex = ayatIndex;
            this.judul = judul;
            this.subjudul = subjudul;
            this.kanan = kanan;
        }
    }

    private final List<HasilCari> daftarTampil = new ArrayList<>();
    private PencarianAdapter adapter;

    private LinearLayout rootMain;
    private LinearLayout bannerLanjutBaca;
    private TextView tvLabelLanjutBaca;
    private TextView tvInfoLanjutBaca;
    private EditText etCariSurah;
    private ListView listSurah;
    private Button btnTemaMain;
    private int temaAktif;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        setTitle("Al-Quran Neo");

        rootMain = findViewById(R.id.rootMain);
        Button btnAsmaulHusna = findViewById(R.id.btnAsmaulHusna);
        Button btnFavorit = findViewById(R.id.btnFavorit);
        btnTemaMain = findViewById(R.id.btnTemaMain);
        bannerLanjutBaca = findViewById(R.id.bannerLanjutBaca);
        tvLabelLanjutBaca = findViewById(R.id.tvLabelLanjutBaca);
        tvInfoLanjutBaca = findViewById(R.id.tvInfoLanjutBaca);
        etCariSurah = findViewById(R.id.etCariSurah);
        listSurah = findViewById(R.id.listSurah);

        btnAsmaulHusna.setOnClickListener(v -> startActivity(new Intent(this, AsmaulHusnaActivity.class)));
        btnFavorit.setOnClickListener(v -> startActivity(new Intent(this, BookmarkActivity.class)));

        btnTemaMain.setOnClickListener(v -> {
            temaAktif = ThemeHelper.gantiTemaBerikutnya(this);
            terapkanTema();
            if (adapter != null) adapter.notifyDataSetChanged();
        });

        try {
            if (CACHE_QURAN == null) {
                InputStream is = getAssets().open("quran.json");
                byte[] buffer = new byte[is.available()];
                is.read(buffer);
                is.close();
                CACHE_QURAN = new JSONArray(new String(buffer, StandardCharsets.UTF_8));
            }

            cariData("");
            adapter = new PencarianAdapter();
            listSurah.setAdapter(adapter);

            listSurah.setOnItemClickListener((parent, view, position, id) -> {
                HasilCari item = daftarTampil.get(position);
                Intent intent = new Intent(MainActivity.this, SurahActivity.class);
                intent.putExtra("surah_index", item.surahIndex);
                if (item.isAyat) {
                    intent.putExtra("target_ayat_index", item.ayatIndex);
                }
                startActivity(intent);
            });

            etCariSurah.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    cariData(s.toString());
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
        temaAktif = ThemeHelper.getTema(this);
        terapkanTema();
        muatTerakhirDibaca();
        if (adapter != null) adapter.notifyDataSetChanged();
    }

    private void terapkanTema() {
        btnTemaMain.setText("Tema: " + ThemeHelper.namaTema(temaAktif));
        rootMain.setBackgroundColor(ThemeHelper.bgUtama(temaAktif));
        etCariSurah.setBackgroundColor(ThemeHelper.bgCard(temaAktif));
        etCariSurah.setTextColor(ThemeHelper.teksUtama(temaAktif));
        etCariSurah.setHintTextColor(ThemeHelper.teksSekunder(temaAktif));
        listSurah.setDivider(new ColorDrawable(ThemeHelper.divider(temaAktif)));
        listSurah.setDividerHeight(1);

        bannerLanjutBaca.setBackgroundColor(ThemeHelper.bgHighlight(temaAktif));
        tvLabelLanjutBaca.setTextColor(ThemeHelper.aksenHijau(temaAktif));
        tvInfoLanjutBaca.setTextColor(ThemeHelper.teksUtama(temaAktif));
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

    private void cariData(String keyword) {
        daftarTampil.clear();
        if (CACHE_QURAN == null) return;

        String rawTrim = keyword.trim();
        String k = normalisasi(rawTrim);

        // 1. Cari di daftar 114 surah
        for (int i = 0; i < CACHE_QURAN.length(); i++) {
            JSONObject s = CACHE_QURAN.optJSONObject(i);
            if (s == null) continue;

            int nomor = s.optInt("nomor");
            String nama = s.optString("nama");
            String arti = s.optString("arti");
            String arab = s.optString("arab");
            int jumlahAyat = s.optJSONArray("ayat").length();

            boolean cocok = k.isEmpty()
                    || String.valueOf(nomor).equals(k)
                    || normalisasi(nama).contains(k)
                    || normalisasi(arti).contains(k);

            if (cocok) {
                daftarTampil.add(new HasilCari(
                        false,
                        i,
                        -1,
                        nama,
                        arti + " • " + jumlahAyat + " Ayat",
                        arab
                ));
            }
        }

        // 2. Jika mengetik minimal 3 huruf, cari juga kata di seluruh 6.236 terjemahan ayat
        if (rawTrim.length() >= 3) {
            String kataKunci = rawTrim.toLowerCase(Locale.ROOT);
            int batasAyat = 45;
            int ketemu = 0;

            for (int i = 0; i < CACHE_QURAN.length() && ketemu < batasAyat; i++) {
                JSONObject s = CACHE_QURAN.optJSONObject(i);
                if (s == null) continue;
                String namaSurah = s.optString("nama");
                JSONArray ayatArr = s.optJSONArray("ayat");
                if (ayatArr == null) continue;

                for (int j = 0; j < ayatArr.length() && ketemu < batasAyat; j++) {
                    JSONObject a = ayatArr.optJSONObject(j);
                    if (a == null) continue;
                    String terjemah = a.optString("terjemah");
                    if (terjemah.toLowerCase(Locale.ROOT).contains(kataKunci)) {
                        int noAyat = a.optInt("nomor");
                        String cuplikan = terjemah.length() > 95 ? terjemah.substring(0, 95) + "..." : terjemah;
                        daftarTampil.add(new HasilCari(
                                true,
                                i,
                                j,
                                "QS. " + namaSurah + " : " + noAyat,
                                cuplikan,
                                "Ayat " + noAyat
                        ));
                        ketemu++;
                    }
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

    private class PencarianAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return daftarTampil.size();
        }

        @Override
        public Object getItem(int position) {
            return daftarTampil.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = getLayoutInflater().inflate(R.layout.item_surah, parent, false);
            }

            HasilCari item = daftarTampil.get(position);
            convertView.setBackgroundColor(item.isAyat ? ThemeHelper.bgHighlight(temaAktif) : ThemeHelper.bgCard(temaAktif));

            TextView tvNomor = convertView.findViewById(R.id.tvNomorSurah);
            TextView tvLatin = convertView.findViewById(R.id.tvNamaLatin);
            TextView tvInfo = convertView.findViewById(R.id.tvInfoSurah);
            TextView tvArab = convertView.findViewById(R.id.tvNamaArab);

            tvNomor.setTextColor(ThemeHelper.aksenHijau(temaAktif));
            tvLatin.setTextColor(ThemeHelper.teksUtama(temaAktif));
            tvInfo.setTextColor(ThemeHelper.teksSekunder(temaAktif));
            tvArab.setTextColor(ThemeHelper.aksenHijau(temaAktif));

            if (item.isAyat) {
                tvNomor.setText("📖");
                tvLatin.setText(item.judul);
                tvInfo.setText(item.subjudul);
                tvArab.setText(item.kanan);
                tvArab.setTextSize(13f);
            } else {
                JSONObject s = CACHE_QURAN.optJSONObject(item.surahIndex);
                tvNomor.setText(s != null ? String.valueOf(s.optInt("nomor")) : "");
                tvLatin.setText(item.judul);
                tvInfo.setText(item.subjudul);
                tvArab.setText(item.kanan);
                tvArab.setTextSize(22f);
            }
            return convertView;
        }
    }
                                        }
