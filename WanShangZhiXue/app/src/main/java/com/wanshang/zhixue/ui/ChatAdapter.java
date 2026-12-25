package com.wanshang.zhixue.ui;

import android.graphics.Bitmap;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.wanshang.zhixue.R;
import com.wanshang.zhixue.data.ChatMessage;
import com.wanshang.zhixue.util.ImageUtils;
import com.wanshang.zhixue.util.MathFormatter;

import java.util.List;

public class ChatAdapter extends RecyclerView.Adapter<ChatAdapter.MsgVH> {

    public interface OnMessageActionListener {
        void onCopy(ChatMessage message);
        void onRegenerate(int position);
        void onNewChatRequested();
    }

    private final List<ChatMessage> messages;
    private final OnMessageActionListener listener;
    private float bodyTextSp = 14.5f;

    public ChatAdapter(List<ChatMessage> messages, OnMessageActionListener listener) {
        this.messages = messages;
        this.listener = listener;
    }

    public void setBodyTextSp(float sp) {
        this.bodyTextSp = sp;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public MsgVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_chat_message, parent, false);
        return new MsgVH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull MsgVH h, int position) {
        ChatMessage m = messages.get(position);
        boolean isUser = ChatMessage.ROLE_USER.equals(m.role);

        h.layoutBubble.setBackgroundResource(isUser ? R.drawable.bg_bubble_user : R.drawable.bg_bubble_ai);
        h.tvRole.setText(isUser ? "我" : (m.isStreaming ? "AI 老师 · 生成中…" : "AI 老师"));
        h.tvContent.setTextSize(bodyTextSp);

        List<String> imgs = m.getExistingImagePaths();
        if (!imgs.isEmpty()) {
            h.ivImage.setVisibility(View.VISIBLE);
            try {
                Bitmap thumb = ImageUtils.decodeSampledWithExif(imgs.get(0), 240);
                h.ivImage.setImageBitmap(thumb);
            } catch (Exception e) {
                h.ivImage.setVisibility(View.GONE);
            }
            if (imgs.size() > 1) {
                h.tvImageBadge.setVisibility(View.VISIBLE);
                h.tvImageBadge.setText("📎 共上传 " + imgs.size() + " 张题目图片");
            } else {
                h.tvImageBadge.setVisibility(View.GONE);
            }
        } else {
            h.ivImage.setImageDrawable(null);
            h.ivImage.setVisibility(View.GONE);
            h.tvImageBadge.setVisibility(View.GONE);
        }

        if (!isUser && m.reasoningContent != null && !m.reasoningContent.isEmpty()) {
            h.tvThinking.setVisibility(View.VISIBLE);
            h.tvThinking.setText("💭 深度思考：\n" + m.reasoningContent);
        } else {
            h.tvThinking.setVisibility(View.GONE);
        }

        if (isUser) {
            String fallback = imgs.size() > 1 ? "[多图题目 · 共" + imgs.size() + "张]" : "[图片题目]";
            String txt = (m.content == null || m.content.trim().isEmpty()) ? fallback : m.content;
            h.tvContent.setText(txt);
        } else {
            if (m.content == null || m.content.isEmpty()) {
                h.tvContent.setText(m.isStreaming ? "正在思考并解析题目…" : "");
            } else {
                h.tvContent.setText(MathFormatter.formatForWatch(m.content));
            }
        }

        if (!isUser && !m.isStreaming) {
            h.layoutAiActions.setVisibility(View.VISIBLE);
            h.btnCopy.setOnClickListener(v -> {
                if (listener != null) listener.onCopy(m);
            });
            h.btnRegen.setOnClickListener(v -> {
                if (listener != null) listener.onRegenerate(h.getAdapterPosition());
            });
            h.btnNewChat.setOnClickListener(v -> {
                if (listener != null) listener.onNewChatRequested();
            });
        } else {
            h.layoutAiActions.setVisibility(View.GONE);
        }
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }

    static class MsgVH extends RecyclerView.ViewHolder {
        LinearLayout layoutBubble;
        TextView tvRole;
        ImageView ivImage;
        TextView tvImageBadge;
        TextView tvThinking;
        TextView tvContent;
        LinearLayout layoutAiActions;
        TextView btnCopy;
        TextView btnRegen;
        TextView btnNewChat;

        MsgVH(@NonNull View itemView) {
            super(itemView);
            layoutBubble = itemView.findViewById(R.id.layoutBubble);
            tvRole = itemView.findViewById(R.id.tvRole);
            ivImage = itemView.findViewById(R.id.ivMessageImage);
            tvImageBadge = itemView.findViewById(R.id.tvImageBadge);
            tvThinking = itemView.findViewById(R.id.tvThinking);
            tvContent = itemView.findViewById(R.id.tvContent);
            layoutAiActions = itemView.findViewById(R.id.layoutAiActions);
            btnCopy = itemView.findViewById(R.id.btnCopyMsg);
            btnRegen = itemView.findViewById(R.id.btnRegenerate);
            btnNewChat = itemView.findViewById(R.id.btnMsgNewChat);
        }
    }
}
