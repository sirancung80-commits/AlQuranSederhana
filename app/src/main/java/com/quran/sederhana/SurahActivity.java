package com.quran.sederhana;

import android.app.Activity;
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

public class SurahActivity extends Activity {

    private JSONArray daftarAyat;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_surah);

        int surahIndex = getIntent().getIntExtra("surah_index", 0);
        ListView listAyat = findViewById(R.id.listAyat);

        try {
            InputStream is = getAssets().open("quran.json");
            byte[] buffer = new byte[is.available()];
            is.read(buffer);
            is.close();

            JSONArray allSurah = new JSONArray(new String(buffer, StandardCharsets.UTF_8));
            JSONObject surah = allSurah.getJSONObject(surahIndex);

            setTitle(surah.optString("nama") + " (" + surah.optString("arti") + ")");
            daftarAyat = surah.getJSONArray("ayat");

            listAyat.setAdapter(new AyatAdapter());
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
                TextView tvNomor = convertView.findViewById(R.id.tvNomorAyat);
                TextView tvArab = convertView.findViewById(R.id.tvTeksArab);
                TextView tvTerjemah = convertView.findViewById(R.id.tvTerjemahan);

                tvNomor.setText("Ayat " + ayat.optInt("nomor"));
                tvArab.setText(ayat.optString("arab"));
                tvTerjemah.setText(ayat.optString("terjemah"));
            }
            return convertView;
        }
    }
}
