package com.example.vayasli;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class MessagesActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_messages);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.messages_root), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_avatar).setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));

        findViewById(R.id.card_match_mohamed).setOnClickListener(v ->
                Toast.makeText(this, "Profil colocataire : Mohamed (95% Match)", Toast.LENGTH_SHORT).show());
        findViewById(R.id.card_match_sarah).setOnClickListener(v ->
                Toast.makeText(this, "Profil colocataire : Sarah (92% Match)", Toast.LENGTH_SHORT).show());

        findViewById(R.id.chat_row_sarah).setOnClickListener(v ->
                startActivity(new Intent(this, VisaDocumentsActivity.class)));
        findViewById(R.id.chat_row_alex).setOnClickListener(v ->
                Toast.makeText(this, "Conversation avec Alex ouverte", Toast.LENGTH_SHORT).show());
        findViewById(R.id.chat_row_group).setOnClickListener(v ->
                Toast.makeText(this, "Groupe Housing ouvert", Toast.LENGTH_SHORT).show());

        findViewById(R.id.nav_feed).setOnClickListener(v ->
                startActivity(new Intent(this, DashboardActivity.class)));
        findViewById(R.id.nav_explore).setOnClickListener(v ->
                startActivity(new Intent(this, HousingActivity.class)));
        findViewById(R.id.nav_jobs).setOnClickListener(v ->
                startActivity(new Intent(this, JobsActivity.class)));
        findViewById(R.id.nav_profile).setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));
    }
}
