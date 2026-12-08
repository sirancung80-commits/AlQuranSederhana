package com.quran.sederhana;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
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
import java.util.Locale;

public class SurahActivity extends Activity {

    private JSONArray daftarAyat;
    private AyatAdapter adapter;
    private SharedPreferences prefs;
    private ListView listAyat;

    private LinearLayout panelAudio;
    private TextView tvStatusAudio;
    private Button btnModeSuara;

    private int surahIndex;
    private int nomorSurah;
    private String namaSurah;
    private int lastSurahIndex;
    private int lastAyatIndex;

    private float ukuranArab;
    private boolean tampilTerjemah;

    // 0 = Arab + Indo, 1 = Arab Saja, 2 = Indo Saja
    private int modeSuara = 0;
    private int playingIndex = -1;
    private boolean sedangPutar = false;

    private MediaPlayer mediaPlayer;
    private TextToSpeech tts;
    private boolean ttsSiap = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_surah);

        prefs = getSharedPreferences("quran_prefs", MODE_PRIVATE);
        ukuranArab = prefs.getFloat("ukuran_arab", 26f);
        tampilTerjemah = prefs.getBoolean("tampil_terjemah", true);
        modeSuara = prefs.getInt("mode_suara", 0);
        lastSurahIndex = prefs.getInt("last_surah_index", -1);
        lastAyatIndex = prefs.getInt("last_ayat_index", -1);

        surahIndex = getIntent().getIntExtra("surah_index", 0);
        int targetAyatIndex = getIntent().getIntExtra("target_ayat_index", -1);

        Button btnKecil = findViewById(R.id.btnKecil);
        Button btnBesar = findViewById(R.id.btnBesar);
        Button btnTerjemah = findViewById(R.id.btnTerjemah);
        Button btnStopAudio = findViewById(R.id.btnStopAudio);
        btnModeSuara = findViewById(R.id.btnModeSuara);
        panelAudio = findViewById(R.id.panelAudio);
        tvStatusAudio = findViewById(R.id.tvStatusAudio);
        listAyat = findViewById(R.id.listAyat);

        btnTerjemah.setText(tampilTerjemah ? "Arti: ON" : "Arti: OFF");
        perbaruiLabelModeSuara();
        siapkanTTS();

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

            adapter = new AyatAdapter();
            listAyat.setAdapter(adapter);

            if (targetAyatIndex >= 0 && targetAyatIndex < daftarAyat.length()) {
                listAyat.setSelection(targetAyatIndex);
            }

            // Ketuk area ayat untuk menyimpan Terakhir Dibaca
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
                btnTerjemah.setText(tampilTerjemah ? "Arti: ON" : "Arti: OFF");
                adapter.notifyDataSetChanged();
            });

            btnModeSuara.setOnClickListener(v -> {
                modeSuara = (modeSuara + 1) % 3;
                prefs.edit().putInt("mode_suara", modeSuara).apply();
                perbaruiLabelModeSuara();
            });

            btnStopAudio.setOnClickListener(v -> hentikanAudio());

        } catch (Exception e) {
            Toast.makeText(this, "Gagal memuat surah: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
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

    private void siapkanTTS() {
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                int hasil = tts.setLanguage(new Locale("id", "ID"));
                ttsSiap = (hasil != TextToSpeech.LANG_MISSING_DATA && hasil != TextToSpeech.LANG_NOT_SUPPORTED);
                tts.setSpeechRate(0.95f);
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override
                    public void onStart(String utteranceId) {}

                    @Override
                    public void onDone(String utteranceId) {
                        runOnUiThread(() -> {
                            if (sedangPutar) {
                                lanjutAyatBerikutnya();
                            }
                        });
                    }

                    @Override
                    public void onError(String utteranceId) {
                        runOnUiThread(() -> {
                            if (sedangPutar) {
                                lanjutAyatBerikutnya();
                            }
                        });
                    }
                });
            }
        });
    }

    private void mulaiPutarAyat(int index) {
        if (daftarAyat == null || index < 0 || index >= daftarAyat.length()) {
            hentikanAudio();
            Toast.makeText(this, "Selesai membaca surah " + namaSurah, Toast.LENGTH_SHORT).show();
            return;
        }

        hentikanMediaPlayerSaja();
        if (tts != null) tts.stop();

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
            // Mode Indonesia Saja
            bacakanTerjemahan(nomorAyat, teksIndo);
        } else {
            // Mode Arab+Indo atau Arab Saja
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
                    bacakanTerjemahan(nomorAyat, teksIndo);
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
            Toast.makeText(this, "Error audio: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            hentikanAudio();
        }
    }

    private void bacakanTerjemahan(int nomorAyat, String teksIndo) {
        if (!ttsSiap || tts == null || teksIndo.isEmpty()) {
            if (!ttsSiap) {
                Toast.makeText(this, "Suara Bahasa Indonesia belum aktif di pengaturan TTS HP", Toast.LENGTH_SHORT).show();
            }
            lanjutAyatBerikutnya();
            return;
        }

        tvStatusAudio.setText("Terjemahan Indonesia • Ayat " + nomorAyat);
        Bundle params = new Bundle();
        tts.speak(teksIndo, TextToSpeech.QUEUE_FLUSH, params, "AYAT_" + nomorAyat);
    }

    private void lanjutAyatBerikutnya() {
        if (!sedangPutar) return;
        mulaiPutarAyat(playingIndex + 1);
    }

    private void hentikanMediaPlayerSaja() {
        if (mediaPlayer != null) {
            try {
                if (mediaPlayer.isPlaying()) {
                    mediaPlayer.stop();
                }
                mediaPlayer.reset();
                mediaPlayer.release();
            } catch (Exception ignored) {}
            mediaPlayer = null;
        }
    }

    private void hentikanAudio() {
        sedangPutar = false;
        playingIndex = -1;
        hentikanMediaPlayerSaja();
        if (tts != null) {
            try {
                tts.stop();
            } catch (Exception ignored) {}
        }
        if (panelAudio != null) {
            panelAudio.setVisibility(View.GONE);
        }
        if (adapter != null) {
            adapter.notifyDataSetChanged();
        }
    }

    @Override
    protected void onDestroy() {
        hentikanAudio();
        if (tts != null) {
            tts.shutdown();
            tts = null;
        }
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
                TextView tvTerjemah = convertView.findViewById(R.id.tvTerjemahan);

                int nomorAyat = ayat.optInt("nomor");
                boolean isPlaying = (position == playingIndex);
                boolean isLastRead = (surahIndex == lastSurahIndex && position == lastAyatIndex);

                if (isPlaying) {
                    container.setBackgroundColor(Color.parseColor("#FFF9C4"));
                    tvNomor.setText("Ayat " + nomorAyat + "  •  Sedang diputar");
                    btnPutar.setText("⏹ Stop");
                } else if (isLastRead) {
                    container.setBackgroundColor(Color.parseColor("#E8F5E9"));
                    tvNomor.setText("Ayat " + nomorAyat + "  •  Terakhir dibaca");
                    btnPutar.setText("▶ Putar");
                } else {
                    container.setBackgroundColor(Color.WHITE);
                    tvNomor.setText("Ayat " + nomorAyat);
                    btnPutar.setText("▶ Putar");
                }

                btnPutar.setOnClickListener(v -> {
                    if (position == playingIndex) {
                        hentikanAudio();
                    } else {
                        mulaiPutarAyat(position);
                    }
                });

                tvArab.setText(ayat.optString("arab"));
                tvArab.setTextSize(TypedValue.COMPLEX_UNIT_SP, ukuranArab);

                tvTerjemah.setText(ayat.optString("terjemah"));
                tvTerjemah.setVisibility(tampilTerjemah ? View.VISIBLE : View.GONE);
            }
            return convertView;
        }
    }
}
