package com.quran.sederhana;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {

    private JSONArray daftarSurah;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        setTitle("Al-Quran & Terjemahan");

        ListView listSurah = findViewById(R.id.listSurah);

        try {
            InputStream is = getAssets().open("quran.json");
            byte[] buffer = new byte[is.available()];
            is.read(buffer);
            is.close();

            String json = new String(buffer, StandardCharsets.UTF_8);
            daftarSurah = new JSONArray(json);

            listSurah.setAdapter(new SurahAdapter());
            listSurah.setOnItemClickListener((parent, view, position, id) -> {
                Intent intent = new Intent(MainActivity.this, SurahActivity.class);
                intent.putExtra("surah_index", position);
                startActivity(intent);
            });
        } catch (Exception e) {
            Toast.makeText(this, "Gagal memuat data: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private class SurahAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return daftarSurah != null ? daftarSurah.length() : 0;
        }

        @Override
        public Object getItem(int position) {
            return daftarSurah.optJSONObject(position);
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

            JSONObject surah = daftarSurah.optJSONObject(position);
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
