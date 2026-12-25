package com.wanshang.zhixue.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.wanshang.zhixue.R;
import com.wanshang.zhixue.data.Conversation;
import com.wanshang.zhixue.data.HistoryDbHelper;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class HistoryActivity extends AppCompatActivity {

    public static final String EXTRA_INITIAL_TAB = "initial_tab";
    public static final int TAB_ALL = 0;
    public static final int TAB_FAV = 1;
    public static final int TAB_WRONG = 2;

    private HistoryDbHelper db;
    private int currentTab = TAB_ALL;
    private TextView tabAll, tabFav, tabWrong, tvEmpty;
    private RecyclerView rvHistory;
    private final List<Conversation> items = new ArrayList<>();
    private HistoryAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);

        db = new HistoryDbHelper(this);
        currentTab = getIntent().getIntExtra(EXTRA_INITIAL_TAB, TAB_ALL);

        tabAll = findViewById(R.id.tabAll);
        tabFav = findViewById(R.id.tabFav);
        tabWrong = findViewById(R.id.tabWrong);
        tvEmpty = findViewById(R.id.tvEmptyHist);
        rvHistory = findViewById(R.id.rvHistory);

        rvHistory.setLayoutManager(new LinearLayoutManager(this));
        adapter = new HistoryAdapter();
        rvHistory.setAdapter(adapter);

        findViewById(R.id.btnHistBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnClearAll).setOnClickListener(v -> confirmClearAll());

        tabAll.setOnClickListener(v -> switchTab(TAB_ALL));
        tabFav.setOnClickListener(v -> switchTab(TAB_FAV));
        tabWrong.setOnClickListener(v -> switchTab(TAB_WRONG));

        switchTab(currentTab);
    }

    @Override
    protected void onResume() {
        super.onResume();
        reloadData();
    }

    private void switchTab(int tab) {
        currentTab = tab;
        tabAll.setBackgroundResource(tab == TAB_ALL ? R.drawable.bg_btn_blue : R.drawable.bg_chip);
        tabFav.setBackgroundResource(tab == TAB_FAV ? R.drawable.bg_btn_blue : R.drawable.bg_chip);
        tabWrong.setBackgroundResource(tab == TAB_WRONG ? R.drawable.bg_btn_blue : R.drawable.bg_chip);
        reloadData();
    }

    private void reloadData() {
        items.clear();
        items.addAll(db.listConversations(currentTab == TAB_FAV, currentTab == TAB_WRONG));
        adapter.notifyDataSetChanged();
        tvEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void confirmClearAll() {
        new AlertDialog.Builder(this)
                .setTitle("清空历史记录")
                .setMessage("确定要清空全部本地对话、收藏与错题记录吗？此操作不可恢复。")
                .setPositiveButton("清空", (d, w) -> {
                    db.clearAllHistory();
                    reloadData();
                    Toast.makeText(this, "已清空全部历史", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.VH> {
        private final SimpleDateFormat sdf = new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA);

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_history, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            Conversation c = items.get(pos);
            h.tvTitle.setText(c.title);
            h.tvTime.setText(sdf.format(new Date(c.updatedAt)));
            h.btnFav.setText(c.isFavorite ? "★" : "☆");
            h.btnWrong.setBackgroundResource(c.isWrongBook ? R.drawable.bg_btn_blue : R.drawable.bg_chip);

            h.itemView.setOnClickListener(v -> {
                Intent i = new Intent(HistoryActivity.this, ChatActivity.class);
                i.putExtra(ChatActivity.EXTRA_CONVERSATION_ID, c.id);
                startActivity(i);
            });

            h.btnFav.setOnClickListener(v -> {
                c.isFavorite = !c.isFavorite;
                db.setFavorite(c.id, c.isFavorite);
                reloadData();
            });

            h.btnWrong.setOnClickListener(v -> {
                c.isWrongBook = !c.isWrongBook;
                db.setWrongBook(c.id, c.isWrongBook);
                reloadData();
            });

            h.btnDel.setOnClickListener(v -> {
                db.deleteConversation(c.id);
                reloadData();
                Toast.makeText(HistoryActivity.this, "已删除", Toast.LENGTH_SHORT).show();
            });
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        class VH extends RecyclerView.ViewHolder {
            TextView tvTitle, tvTime, btnFav, btnWrong, btnDel;

            VH(@NonNull View itemView) {
                super(itemView);
                tvTitle = itemView.findViewById(R.id.tvConvTitle);
                tvTime = itemView.findViewById(R.id.tvConvTime);
                btnFav = itemView.findViewById(R.id.btnItemFav);
                btnWrong = itemView.findViewById(R.id.btnItemWrong);
                btnDel = itemView.findViewById(R.id.btnItemDel);
            }
        }
    }
}
