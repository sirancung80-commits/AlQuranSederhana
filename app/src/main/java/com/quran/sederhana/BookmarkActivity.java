package com.quran.sederhana;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

public class BookmarkActivity extends Activity {

    private JSONArray daftarFavorit = new JSONArray();
    private FavoritAdapter adapter;
    private int temaAktif;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTitle("Ayat Favorit");

        temaAktif = ThemeHelper.getTema(this);
        ListView list = new ListView(this);
        list.setBackgroundColor(ThemeHelper.bgUtama(temaAktif));
        list.setDivider(new ColorDrawable(ThemeHelper.divider(temaAktif)));
        list.setDividerHeight(1);
        setContentView(list);

        muatData();
        adapter = new FavoritAdapter();
        list.setAdapter(adapter);

        list.setOnItemClickListener((parent, view, position, id) -> {
            JSONObject item = daftarFavorit.optJSONObject(position);
            if (item != null) {
                Intent intent = new Intent(this, SurahActivity.class);
                intent.putExtra("surah_index", item.optInt("surah_index"));
                intent.putExtra("target_ayat_index", item.optInt("ayat_index"));
                startActivity(intent);
            }
        });

        list.setOnItemLongClickListener((parent, view, position, id) -> {
            new AlertDialog.Builder(this)
                    .setTitle("Hapus Favorit")
                    .setMessage("Hapus ayat ini dari daftar favorit?")
                    .setPositiveButton("Hapus", (d, w) -> hapusFavorit(position))
                    .setNegativeButton("Batal", null)
                    .show();
            return true;
        });
    }

    private void muatData() {
        SharedPreferences prefs = getSharedPreferences("quran_prefs", MODE_PRIVATE);
        try {
            daftarFavorit = new JSONArray(prefs.getString("bookmarks_json", "[]"));
        } catch (Exception e) {
            daftarFavorit = new JSONArray();
        }
        if (daftarFavorit.length() == 0) {
            Toast.makeText(this, "Belum ada ayat favorit (tekan tahan ayat untuk menyimpan)", Toast.LENGTH_LONG).show();
        }
    }

    private void hapusFavorit(int index) {
        JSONArray baru = new JSONArray();
        for (int i = 0; i < daftarFavorit.length(); i++) {
            if (i != index) baru.put(daftarFavorit.optJSONObject(i));
        }
        getSharedPreferences("quran_prefs", MODE_PRIVATE)
                .edit()
                .putString("bookmarks_json", baru.toString())
                .apply();
        daftarFavorit = baru;
        adapter.notifyDataSetChanged();
    }

    private class FavoritAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return daftarFavorit.length();
        }

        @Override
        public Object getItem(int position) {
            return daftarFavorit.optJSONObject(position);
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

            JSONObject item = daftarFavorit.optJSONObject(position);
            convertView.setBackgroundColor(ThemeHelper.bgCard(temaAktif));

            TextView tvNomor = convertView.findViewById(R.id.tvNomorSurah);
            TextView tvLatin = convertView.findViewById(R.id.tvNamaLatin);
            TextView tvInfo = convertView.findViewById(R.id.tvInfoSurah);
            TextView tvArab = convertView.findViewById(R.id.tvNamaArab);

            tvNomor.setTextColor(ThemeHelper.aksenHijau(temaAktif));
            tvLatin.setTextColor(ThemeHelper.teksUtama(temaAktif));
            tvInfo.setTextColor(ThemeHelper.teksSekunder(temaAktif));
            tvArab.setTextColor(ThemeHelper.aksenHijau(temaAktif));

            if (item != null) {
                tvNomor.setText("★");
                tvLatin.setText("QS. " + item.optString("surah_nama") + " : Ayat " + item.optInt("ayat_nomor"));
                tvInfo.setText(item.optString("terjemah"));
                tvArab.setText("");
            }
            return convertView;
        }
    }
}
