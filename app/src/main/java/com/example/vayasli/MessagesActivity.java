package com.example.vayasli;

import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.List;
import java.util.Locale;

/**
 * Messagerie réelle entre tous les utilisateurs (Candidat <-> Candidat et Candidat <-> Admin)
 * sauvegardée dans SQLite via ChatRepository.
 */
public class MessagesActivity extends AppCompatActivity {

    private AuthManager authManager;
    private User currentUser;
    private User selectedPartner;

    private View panelChatList, panelChatThread;
    private EditText etSearchUser, etChatInput;
    private LinearLayout containerChatUsers, containerThreadMessages;
    private ScrollView scrollThreadMessages;
    private TextView tvThreadName, tvThreadRole, tvChatSubtitle;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        authManager = AuthManager.getInstance(this);
        currentUser = authManager.requireAuthenticated(this);
        if (currentUser == null) return;

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_messages);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.messages_root), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            boolean imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime());

            int bottomPadding = Math.max(systemBars.bottom, ime.bottom);
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, bottomPadding);

            View candNav = findViewById(R.id.candidate_bottom_nav);
            View adminNav = findViewById(R.id.admin_bottom_nav);
            if (imeVisible) {
                if (candNav != null) candNav.setVisibility(View.GONE);
                if (adminNav != null) adminNav.setVisibility(View.GONE);
                if (scrollThreadMessages != null) {
                    scrollThreadMessages.post(() -> scrollThreadMessages.fullScroll(View.FOCUS_DOWN));
                }
            } else if (currentUser != null) {
                if (candNav != null) {
                    candNav.setVisibility(currentUser.role == User.Role.ADMIN ? View.GONE : View.VISIBLE);
                }
                if (adminNav != null) {
                    adminNav.setVisibility(currentUser.role == User.Role.ADMIN ? View.VISIBLE : View.GONE);
                }
            }
            return insets;
        });

        panelChatList = findViewById(R.id.panel_chat_list);
        panelChatThread = findViewById(R.id.panel_chat_thread);
        etSearchUser = findViewById(R.id.et_chat_search_user);
        etChatInput = findViewById(R.id.et_chat_input);
        containerChatUsers = findViewById(R.id.container_chat_users);
        containerThreadMessages = findViewById(R.id.container_thread_messages);
        scrollThreadMessages = findViewById(R.id.scroll_thread_messages);
        tvThreadName = findViewById(R.id.tv_thread_name);
        tvThreadRole = findViewById(R.id.tv_thread_role);
        tvChatSubtitle = findViewById(R.id.tv_chat_subtitle);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_thread_back).setOnClickListener(v -> showDirectoryView());

        findViewById(R.id.btn_chat_send).setOnClickListener(v -> sendCurrentMessage());

        etSearchUser.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                refreshUsersList(s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        // Barres de navigation unifiées (chacune s'affiche uniquement pour son rôle)
        CandidateNavHelper.setup(this, CandidateNavHelper.TAB_MESSAGES);
        AdminNavHelper.setup(this, AdminNavHelper.TAB_MESSAGES);

        refreshUsersList("");
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (selectedPartner != null) {
            refreshThreadMessages();
        } else if (etSearchUser != null) {
            refreshUsersList(etSearchUser.getText().toString());
        }
    }

    private void showDirectoryView() {
        selectedPartner = null;
        panelChatThread.setVisibility(View.GONE);
        panelChatList.setVisibility(View.VISIBLE);
        refreshUsersList(etSearchUser.getText().toString());
    }

    private void openConversation(User partner) {
        selectedPartner = partner;
        panelChatList.setVisibility(View.GONE);
        panelChatThread.setVisibility(View.VISIBLE);
        tvThreadName.setText(partner.fullName);
        tvThreadRole.setText(partner.role == User.Role.ADMIN ? "ADMINISTRATEUR • VAYASLI" : "CANDIDAT • " + partner.email);
        refreshThreadMessages();
    }

    private void refreshUsersList(String query) {
        containerChatUsers.removeAllViews();
        List<User> users = authManager.chat().getChattableUsers(query);
        tvChatSubtitle.setText(users.size() + " utilisateur(s) disponible(s) pour discuter");

        if (users.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Aucun utilisateur trouvé pour cette recherche.");
            empty.setTextColor(Color.parseColor("#64748B"));
            empty.setTextSize(13f);
            empty.setPadding(dp(8), dp(24), dp(8), dp(24));
            containerChatUsers.addView(empty);
            return;
        }

        for (User u : users) {
            containerChatUsers.addView(buildUserChatRow(u));
        }
    }

    private View buildUserChatRow(User user) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.bg_card_white);
        row.setPadding(dp(14), dp(14), dp(14), dp(14));
        row.setClickable(true);
        row.setFocusable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(10);
        row.setLayoutParams(lp);

        // Initials avatar
        TextView avatar = new TextView(this);
        String initial = (user.fullName != null && !user.fullName.trim().isEmpty())
                ? user.fullName.trim().substring(0, 1).toUpperCase(Locale.FRANCE) : "U";
        avatar.setText(initial);
        avatar.setTextColor(Color.WHITE);
        avatar.setTextSize(16f);
        avatar.setTypeface(null, Typeface.BOLD);
        avatar.setGravity(Gravity.CENTER);
        avatar.setBackgroundResource(user.role == User.Role.ADMIN
                ? R.drawable.bg_card_navy : R.drawable.bg_pill_active);
        LinearLayout.LayoutParams avLp = new LinearLayout.LayoutParams(dp(44), dp(44));
        avLp.setMarginEnd(dp(12));
        avatar.setLayoutParams(avLp);
        row.addView(avatar);

        // Middle column: Name + Role + Last message
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout topLine = new LinearLayout(this);
        topLine.setOrientation(LinearLayout.HORIZONTAL);
        topLine.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvName = new TextView(this);
        tvName.setText(user.fullName);
        tvName.setTextColor(Color.parseColor("#0F172A"));
        tvName.setTextSize(15f);
        tvName.setTypeface(null, Typeface.BOLD);
        topLine.addView(tvName);

        TextView badge = new TextView(this);
        badge.setText(user.role == User.Role.ADMIN ? "ADMIN" : "CANDIDAT");
        badge.setTextSize(9f);
        badge.setTypeface(null, Typeface.BOLD);
        badge.setPadding(dp(7), dp(2), dp(7), dp(2));
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bLp.setMarginStart(dp(8));
        badge.setLayoutParams(bLp);
        if (user.role == User.Role.ADMIN) {
            badge.setBackgroundResource(R.drawable.bg_card_navy);
            badge.setTextColor(Color.WHITE);
        } else {
            badge.setBackgroundResource(R.drawable.bg_pill_badge);
            badge.setTextColor(Color.parseColor("#1D4ED8"));
        }
        topLine.addView(badge);
        col.addView(topLine);

        ChatMessage last = authManager.chat().getLastMessageWith(user.id);
        TextView tvPreview = new TextView(this);
        tvPreview.setSingleLine(true);
        tvPreview.setTextSize(12f);
        if (last != null) {
            String prefix = last.senderId.equals(currentUser.id) ? "Vous : " : "";
            tvPreview.setText(prefix + last.content);
            tvPreview.setTextColor(Color.parseColor("#475569"));
        } else {
            tvPreview.setText("Appuyez pour démarrer une discussion");
            tvPreview.setTextColor(Color.parseColor("#94A3B8"));
        }
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pLp.topMargin = dp(3);
        tvPreview.setLayoutParams(pLp);
        col.addView(tvPreview);

        row.addView(col);

        if (last != null) {
            TextView tvTime = new TextView(this);
            tvTime.setText(last.createdAt);
            tvTime.setTextColor(Color.parseColor("#94A3B8"));
            tvTime.setTextSize(10f);
            row.addView(tvTime);
        }

        row.setOnClickListener(v -> openConversation(user));
        return row;
    }

    private void refreshThreadMessages() {
        if (selectedPartner == null) return;
        containerThreadMessages.removeAllViews();

        List<ChatMessage> messages = authManager.chat().getConversation(selectedPartner.id);
        if (messages.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Aucun message pour le moment.\nEnvoyez le premier message à " + selectedPartner.fullName + " !");
            empty.setGravity(Gravity.CENTER);
            empty.setTextColor(Color.parseColor("#64748B"));
            empty.setTextSize(13f);
            empty.setPadding(dp(16), dp(36), dp(16), dp(36));
            containerThreadMessages.addView(empty);
            return;
        }

        for (ChatMessage msg : messages) {
            boolean isMine = msg.senderId.equals(currentUser.id);
            LinearLayout wrapper = new LinearLayout(this);
            wrapper.setOrientation(LinearLayout.VERTICAL);
            wrapper.setGravity(isMine ? Gravity.END : Gravity.START);
            LinearLayout.LayoutParams wLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            wLp.bottomMargin = dp(10);
            wrapper.setLayoutParams(wLp);

            TextView bubble = new TextView(this);
            bubble.setText(msg.content);
            bubble.setTextSize(14f);
            bubble.setPadding(dp(14), dp(10), dp(14), dp(10));
            bubble.setMaxWidth(dp(270));
            if (isMine) {
                bubble.setBackgroundResource(R.drawable.bg_pill_active);
                bubble.setTextColor(Color.WHITE);
            } else {
                bubble.setBackgroundResource(R.drawable.bg_card_white);
                bubble.setTextColor(Color.parseColor("#0F172A"));
            }
            wrapper.addView(bubble);

            TextView ts = new TextView(this);
            ts.setText(msg.createdAt);
            ts.setTextColor(Color.parseColor("#94A3B8"));
            ts.setTextSize(10f);
            LinearLayout.LayoutParams tsLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tsLp.topMargin = dp(3);
            ts.setLayoutParams(tsLp);
            wrapper.addView(ts);

            containerThreadMessages.addView(wrapper);
        }

        scrollThreadMessages.post(() -> scrollThreadMessages.fullScroll(View.FOCUS_DOWN));
    }

    private void sendCurrentMessage() {
        if (selectedPartner == null) return;
        String text = etChatInput.getText().toString().trim();
        if (text.isEmpty()) return;

        boolean ok = authManager.chat().sendMessage(selectedPartner.id, text);
        if (ok) {
            etChatInput.setText("");
            refreshThreadMessages();
        } else {
            Toast.makeText(this, "Impossible d'envoyer le message.", Toast.LENGTH_SHORT).show();
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
