package com.quran.sederhana;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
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
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class DoaHarianActivity extends Activity {

    private JSONArray semuaDoa = new JSONArray();
    private final List<Integer> indeksTampil = new ArrayList<>();
    private DoaAdapter adapter;
    private int temaAktif;

    private MediaPlayer mediaPlayer;
    private int playingNomor = -1;
    private boolean sedangPutar = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTitle("Doa Harian Lengkap");
        temaAktif = ThemeHelper.getTema(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(ThemeHelper.bgUtama(temaAktif));

        EditText etCari = new EditText(this);
        etCari.setHint("Cari doa (tidur, makan, orang tua, safar...)");
        etCari.setSingleLine(true);
        etCari.setPadding(36, 32, 36, 32);
        etCari.setTextSize(14f);
        etCari.setBackgroundColor(ThemeHelper.bgCard(temaAktif));
        etCari.setTextColor(ThemeHelper.teksUtama(temaAktif));
        etCari.setHintTextColor(ThemeHelper.teksSekunder(temaAktif));
        root.addView(etCari);

        ListView listDoa = new ListView(this);
        listDoa.setDivider(new ColorDrawable(ThemeHelper.divider(temaAktif)));
        listDoa.setDividerHeight(1);
        root.addView(listDoa, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        setContentView(root);

        try {
            InputStream is = getAssets().open("doa.json");
            byte[] buffer = new byte[is.available()];
            is.read(buffer);
            is.close();
            semuaDoa = new JSONArray(new String(buffer, StandardCharsets.UTF_8));
        } catch (Exception e) {
            Toast.makeText(this, "Gagal memuat doa: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }

        filterDoa("");
        adapter = new DoaAdapter();
        listDoa.setAdapter(adapter);

        etCari.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterDoa(s.toString());
                adapter.notifyDataSetChanged();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        listDoa.setOnItemLongClickListener((parent, view, position, id) -> {
            JSONObject doa = semuaDoa.optJSONObject(indeksTampil.get(position));
            if (doa != null) {
                tampilkanMenuDoa(doa);
            }
            return true;
        });
    }

    private void filterDoa(String keyword) {
        indeksTampil.clear();
        String k = keyword.toLowerCase(Locale.ROOT).trim();
        for (int i = 0; i < semuaDoa.length(); i++) {
            JSONObject d = semuaDoa.optJSONObject(i);
            if (d == null) continue;
            if (k.isEmpty()) {
                indeksTampil.add(i);
            } else {
                String judul = d.optString("judul").toLowerCase(Locale.ROOT);
                String arti = d.optString("arti").toLowerCase(Locale.ROOT);
                if (judul.contains(k) || arti.contains(k)) {
                    indeksTampil.add(i);
                }
            }
        }
    }

    private void tampilkanMenuDoa(JSONObject doa) {
        String judul = doa.optString("judul");
        String arab = doa.optString("arab");
        String latin = doa.optString("latin");
        String arti = doa.optString("arti");

        String teksLengkap = judul + "\n\n" + arab + "\n\n" + latin + "\n\nArtinya:\n\"" + arti + "\"";
        String[] opsi = {"Salin Doa", "Bagikan Doa (WhatsApp / Lainnya)"};

        new AlertDialog.Builder(this)
                .setTitle(judul)
                .setItems(opsi, (dialog, which) -> {
                    if (which == 0) {
                        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                        if (cm != null) {
                            cm.setPrimaryClip(ClipData.newPlainText("Doa Harian", teksLengkap));
                            Toast.makeText(this, "Doa disalin ke papan klip", Toast.LENGTH_SHORT).show();
                        }
                    } else if (which == 1) {
                        Intent share = new Intent(Intent.ACTION_SEND);
                        share.setType("text/plain");
                        share.putExtra(Intent.EXTRA_TEXT, teksLengkap);
                        startActivity(Intent.createChooser(share, "Bagikan doa via"));
                    }
                })
                .show();
    }

    private void putarSuaraDoa(JSONObject doa) {
        int nomor = doa.optInt("nomor");
        if (playingNomor == nomor) {
            hentikanAudio();
            return;
        }

        hentikanAudio();
        sedangPutar = true;
        playingNomor = nomor;
        adapter.notifyDataSetChanged();

        String arab = doa.optString("arab");
        String arti = doa.optString("arti");
        List<String> antrean = new ArrayList<>();
        if (!arab.isEmpty()) antrean.add("ar|" + arab);
        if (!arti.isEmpty()) {
            for (String bagian : pecahTeks(arti)) {
                antrean.add("id|" + bagian);
            }
        }
        putarAntrean(antrean, 0);
    }

    private void putarAntrean(List<String> antrean, int idx) {
        if (!sedangPutar || idx >= antrean.size()) {
            hentikanAudio();
            return;
        }

        String[] split = antrean.get(idx).split("\\|", 2);
        String lang = split[0];
        String teks = split[1];

        try {
            String encoded = URLEncoder.encode(teks, "UTF-8");
            String url = "https://translate.google.com/translate_tts?ie=UTF-8&client=tw-ob&tl=" + lang + "&q=" + encoded;

            Map<String, String> headers = new HashMap<>();
            headers.put("User-Agent", "Mozilla/5.0 (Linux; Android 11) AppleWebKit/537.36");

            hentikanMediaPlayerSaja();
            mediaPlayer = new MediaPlayer();
            mediaPlayer.setAudioAttributes(new AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build());
            mediaPlayer.setDataSource(this, Uri.parse(url), headers);
            mediaPlayer.setOnPreparedListener(mp -> {
                if (sedangPutar) mp.start();
            });
            mediaPlayer.setOnCompletionListener(mp -> {
                if (sedangPutar) putarAntrean(antrean, idx + 1);
            });
            mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                Toast.makeText(this, "Gagal memuat suara doa (cek internet)", Toast.LENGTH_SHORT).show();
                hentikanAudio();
                return true;
            });
            mediaPlayer.prepareAsync();
        } catch (Exception e) {
            hentikanAudio();
        }
    }

    private List<String> pecahTeks(String teks) {
        List<String> hasil = new ArrayList<>();
        String sisa = teks.trim();
        int batas = 170;
        while (sisa.length() > batas) {
            int potong = sisa.lastIndexOf(" ", batas);
            if (potong <= 30) potong = batas;
            hasil.add(sisa.substring(0, potong).trim());
            sisa = sisa.substring(potong).trim();
        }
        if (!sisa.isEmpty()) hasil.add(sisa);
        return hasil;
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
        playingNomor = -1;
        hentikanMediaPlayerSaja();
        if (adapter != null) adapter.notifyDataSetChanged();
    }

    @Override
    protected void onDestroy() {
        hentikanAudio();
        super.onDestroy();
    }

    private class DoaAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return indeksTampil.size();
        }

        @Override
        public Object getItem(int position) {
            return semuaDoa.optJSONObject(indeksTampil.get(position));
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            LinearLayout card;
            TextView tvJudul, tvArab, tvLatin, tvArti;
            Button btnSuara;

            if (convertView == null) {
                card = new LinearLayout(DoaHarianActivity.this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(36, 32, 36, 32);

                LinearLayout header = new LinearLayout(DoaHarianActivity.this);
                header.setOrientation(LinearLayout.HORIZONTAL);
                header.setGravity(Gravity.CENTER_VERTICAL);

                tvJudul = new TextView(DoaHarianActivity.this);
                tvJudul.setTextSize(15f);
                tvJudul.setTypeface(null, Typeface.BOLD);
                header.addView(tvJudul, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                btnSuara = new Button(DoaHarianActivity.this);
                btnSuara.setFocusable(false);
                btnSuara.setFocusableInTouchMode(false);
                btnSuara.setTextSize(11f);
                header.addView(btnSuara, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                ));
                card.addView(header);

                tvArab = new TextView(DoaHarianActivity.this);
                tvArab.setGravity(Gravity.END);
                tvArab.setTextSize(TypedValue.COMPLEX_UNIT_SP, 25f);
                tvArab.setPadding(0, 18, 0, 14);
                card.addView(tvArab);

                tvLatin = new TextView(DoaHarianActivity.this);
                tvLatin.setTextSize(13f);
                tvLatin.setTypeface(null, Typeface.ITALIC);
                tvLatin.setPadding(0, 0, 0, 12);
                card.addView(tvLatin);

                tvArti = new TextView(DoaHarianActivity.this);
                tvArti.setTextSize(14f);
                card.addView(tvArti);

                card.setTag(new Object[]{tvJudul, btnSuara, tvArab, tvLatin, tvArti});
            } else {
                card = (LinearLayout) convertView;
                Object[] holders = (Object[]) card.getTag();
                tvJudul = (TextView) holders[0];
                btnSuara = (Button) holders[1];
                tvArab = (TextView) holders[2];
                tvLatin = (TextView) holders[3];
                tvArti = (TextView) holders[4];
            }

            JSONObject doa = semuaDoa.optJSONObject(indeksTampil.get(position));
            if (doa != null) {
                int nomor = doa.optInt("nomor");
                boolean isPlaying = (nomor == playingNomor);

                card.setBackgroundColor(isPlaying ? ThemeHelper.bgPlaying(temaAktif) : ThemeHelper.bgCard(temaAktif));
                tvJudul.setTextColor(ThemeHelper.aksenHijau(temaAktif));
                tvJudul.setText(nomor + ". " + doa.optString("judul"));

                btnSuara.setText(isPlaying ? "⏹ Stop" : "▶ Suara");
                btnSuara.setOnClickListener(v -> putarSuaraDoa(doa));

                tvArab.setTypeface(ThemeHelper.getFontMushaf(DoaHarianActivity.this));
                tvArab.setTextColor(ThemeHelper.teksArab(temaAktif));
                tvArab.setText(doa.optString("arab"));

                String latin = doa.optString("latin");
                tvLatin.setVisibility(latin.isEmpty() ? View.GONE : View.VISIBLE);
                tvLatin.setTextColor(ThemeHelper.aksenHijau(temaAktif));
                tvLatin.setText(latin);

                tvArti.setTextColor(ThemeHelper.teksSekunder(temaAktif));
                tvArti.setText(doa.optString("arti"));
            }

            return card;
        }
    }
                            }
