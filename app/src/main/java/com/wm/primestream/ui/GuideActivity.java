package com.wm.primestream.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.RecyclerView;

import com.wm.primestream.R;
import com.wm.primestream.data.ContentRepository;
import com.wm.primestream.data.NowPlaying;
import com.wm.primestream.model.Category;
import com.wm.primestream.model.ServerProfile;
import com.wm.primestream.model.StreamItem;
import com.wm.primestream.player.PlayerActivity;
import com.wm.primestream.ui.adapter.RowAdapter;
import com.wm.primestream.util.Prefs;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Categories -> Channels -> (this screen's own program strip) -> Player, all on one
 * screen, reached from the Home rail. Real channels come from whichever server is
 * active on Home; the "now playing" strip is honest about not having real schedule
 * data until a server has an XMLTV/EPG URL configured (see ServerProfile.epgUrl).
 *
 * Selecting a channel is a two-step gesture, same as Apple TV / Google TV:
 *   1st OK  -> preview panel (channel info, no playback yet)
 *   2nd OK (or the Watch button) -> PlayerActivity, full screen
 *   BACK while previewing -> dismiss the preview and stay on the guide
 */
public class GuideActivity extends AppCompatActivity {

    private Prefs prefs;
    private ContentRepository repo;

    private TextView guideServerLabel, hdrGuideChannels, guideEmptyState;
    private LinearLayout chipRow, previewPanel;
    private ProgressBar guideProgress;
    private RecyclerView rvChannels;
    private RowAdapter adChannels;

    private TextView pvLogo, pvChan, pvTitle, pvSub, pvWatch;

    private ServerProfile activeServer;
    private final List<Category> categories = new ArrayList<>();
    private final List<StreamItem> currentItems = new ArrayList<>();
    private String activeCategoryId = "";
    private String activeCategoryName = "";
    private int activeChipIndex = 0;

    /** Position in currentItems currently sitting in the preview panel, or -1. */
    private int previewPosition = -1;
    private StreamItem previewItem;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_guide);

        prefs = new Prefs(this);
        repo = ContentRepository.get(this);

        guideServerLabel = findViewById(R.id.guideServerLabel);
        hdrGuideChannels = findViewById(R.id.hdrGuideChannels);
        guideEmptyState = findViewById(R.id.guideEmptyState);
        guideProgress = findViewById(R.id.guideProgress);
        chipRow = findViewById(R.id.chipRow);
        previewPanel = findViewById(R.id.previewPanel);
        rvChannels = findViewById(R.id.listGuideChannels);

        pvLogo = findViewById(R.id.pvLogo);
        pvChan = findViewById(R.id.pvChan);
        pvTitle = findViewById(R.id.pvTitle);
        pvSub = findViewById(R.id.pvSub);
        pvWatch = findViewById(R.id.pvWatch);
        pvWatch.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                commit();
            }
        });

        adChannels = RowAdapter.attach(rvChannels);
        adChannels.setOnClick(new RowAdapter.OnClick() {
            @Override
            public void onClick(int position, RowAdapter.Row row) {
                if (!(row.tag instanceof StreamItem)) return;
                if (position == previewPosition) {
                    commit();
                    return;
                }
                previewPosition = position;
                previewItem = (StreamItem) row.tag;
                adChannels.setActivated(position);
                showPreview(previewItem);
            }
        });

        loadActiveServer();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // The active server (or its channel list) may have changed on Home since we
        // were last here.
        loadActiveServer();
    }

    private void loadActiveServer() {
        List<ServerProfile> servers = prefs.getServers();
        ServerProfile chosen = null;
        String activeId = prefs.getActiveServerId();
        for (ServerProfile s : servers) {
            if (s.id.equals(activeId)) chosen = s;
        }
        if (chosen == null && !servers.isEmpty()) chosen = servers.get(0);

        if (chosen == null) {
            activeServer = null;
            guideServerLabel.setText("");
            chipRow.removeAllViews();
            adChannels.submit(new ArrayList<RowAdapter.Row>());
            showEmpty(getString(R.string.guide_no_server));
            return;
        }

        if (chosen == activeServer || chosen.id.equals(activeServer == null ? "" : activeServer.id)) {
            return; // already showing this server, don't reset the user's chip/scroll position
        }
        activeServer = chosen;
        guideServerLabel.setText(activeServer.label());
        loadCategories();
    }

    private void loadCategories() {
        showLoading(true);
        repo.loadCategories(activeServer, StreamItem.KIND_LIVE,
                new ContentRepository.Callback<List<Category>>() {
                    @Override
                    public void onResult(List<Category> value) {
                        categories.clear();
                        categories.addAll(value);
                        buildChips();
                        activeChipIndex = 0;
                        activeCategoryId = "";
                        activeCategoryName = getString(R.string.guide_chip_all);
                        loadChannels();
                    }

                    @Override
                    public void onError(String message) {
                        showLoading(false);
                        chipRow.removeAllViews();
                        adChannels.submit(new ArrayList<RowAdapter.Row>());
                        showEmpty(message);
                    }
                });
    }

    private void loadChannels() {
        showLoading(true);
        hidePreview();
        repo.loadStreams(activeServer, StreamItem.KIND_LIVE, activeCategoryId,
                new ContentRepository.Callback<List<StreamItem>>() {
                    @Override
                    public void onResult(List<StreamItem> value) {
                        currentItems.clear();
                        currentItems.addAll(value);
                        renderChannels();
                    }

                    @Override
                    public void onError(String message) {
                        showLoading(false);
                        adChannels.submit(new ArrayList<RowAdapter.Row>());
                        showEmpty(message);
                    }
                });
    }

    private void renderChannels() {
        showLoading(false);
        hdrGuideChannels.setText(currentItems.isEmpty()
                ? getString(R.string.col_channels)
                : activeCategoryName.toUpperCase(Locale.US) + "  ·  " + currentItems.size());

        List<RowAdapter.Row> rows = new ArrayList<>();
        for (StreamItem s : currentItems) {
            RowAdapter.Row r = new RowAdapter.Row(s.name, "Live now  ·  no guide data yet").tag(s);
            if (s.number > 0) r.badge(String.valueOf(s.number));
            rows.add(r);
        }
        adChannels.submit(rows);
        if (rows.isEmpty()) {
            showEmpty(getString(R.string.guide_no_channels));
        } else {
            guideEmptyState.setVisibility(View.GONE);
            RowAdapter.focusPosition(rvChannels, 0);
        }
    }

    // ------------------------------------------------------------------
    // Category chips
    // ------------------------------------------------------------------

    private void buildChips() {
        chipRow.removeAllViews();
        addChip(getString(R.string.guide_chip_all), null, 0);
        for (int i = 0; i < categories.size(); i++) {
            addChip(categories.get(i).name, categories.get(i), i + 1);
        }
    }

    private void addChip(String label, final Category category, final int chipIndex) {
        TextView chip = new TextView(this);
        int padH = dp(16), padV = dp(8);
        chip.setPadding(padH, padV, padH, padV);
        chip.setText(label);
        chip.setTextSize(13);
        chip.setTextColor(getResources().getColor(R.color.text_primary));
        chip.setBackgroundResource(R.drawable.bg_chip);
        chip.setFocusable(true);
        chip.setActivated(chipIndex == activeChipIndex);
        LinearLayout.LayoutParams lp =
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd(dp(8));
        chip.setLayoutParams(lp);
        chip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (chipIndex == activeChipIndex) return;
                activeChipIndex = chipIndex;
                for (int i = 0; i < chipRow.getChildCount(); i++) {
                    chipRow.getChildAt(i).setActivated(i == chipIndex);
                }
                activeCategoryId = category == null ? "" : category.id;
                activeCategoryName = category == null ? getString(R.string.guide_chip_all) : category.name;
                loadChannels();
            }
        });
        chipRow.addView(chip);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    // ------------------------------------------------------------------
    // Preview / commit (the two-step select)
    // ------------------------------------------------------------------

    private void showPreview(StreamItem item) {
        previewPanel.setVisibility(View.VISIBLE);
        pvLogo.setText("▶");
        pvChan.setText(item.name.toUpperCase(Locale.US));
        pvTitle.setText(getString(R.string.guide_no_data_title));
        String sub = item.subtitle();
        pvSub.setText((sub.isEmpty() ? "" : sub + "\n\n") + getString(R.string.guide_no_data_body));
    }

    private void hidePreview() {
        previewPanel.setVisibility(View.GONE);
        previewPosition = -1;
        previewItem = null;
        adChannels.setActivated(-1);
    }

    private void commit() {
        if (previewItem == null || previewPosition < 0) return;
        NowPlaying.set(currentItems, previewPosition, activeCategoryName);
        startActivity(new Intent(GuideActivity.this, PlayerActivity.class));
    }

    // ------------------------------------------------------------------

    private void showLoading(boolean loading) {
        guideProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
        if (loading) guideEmptyState.setVisibility(View.GONE);
    }

    private void showEmpty(String message) {
        guideProgress.setVisibility(View.GONE);
        guideEmptyState.setVisibility(View.VISIBLE);
        guideEmptyState.setText(message);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK && previewPosition >= 0) {
            hidePreview();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public void onBackPressed() {
        if (previewPosition >= 0) {
            hidePreview();
            return;
        }
        super.onBackPressed();
    }
}
