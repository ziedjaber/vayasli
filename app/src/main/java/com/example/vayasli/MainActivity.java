package com.example.vayasli;

import android.content.Intent;
import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class MainActivity extends AppCompatActivity {

    private AuthManager authManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        authManager = AuthManager.getInstance(this);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        setupClickListeners();
    }

    private void setupClickListeners() {
        findViewById(R.id.btn_connexion).setOnClickListener(v -> {
            if (authManager.isLoggedIn()) {
                authManager.redirectAfterAuth(this);
            } else {
                startActivity(new Intent(MainActivity.this, LoginActivity.class));
            }
        });

        findViewById(R.id.btn_start_free).setOnClickListener(v -> {
            if (authManager.isLoggedIn()) {
                authManager.redirectAfterAuth(this);
            } else {
                startActivity(new Intent(MainActivity.this, SignupActivity.class));
            }
        });

        findViewById(R.id.btn_destinations).setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, HousingActivity.class)));

        findViewById(R.id.btn_see_all_destinations).setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, HousingActivity.class)));

        findViewById(R.id.btn_create_account).setOnClickListener(v -> {
            if (authManager.isLoggedIn()) {
                authManager.redirectAfterAuth(this);
            } else {
                startActivity(new Intent(MainActivity.this, SignupActivity.class));
            }
        });

        // Bottom Navigation Tabs
        findViewById(R.id.tab_home).setOnClickListener(v -> {
            if (authManager.isLoggedIn()) {
                authManager.redirectAfterAuth(this);
            } else {
                startActivity(new Intent(MainActivity.this, LoginActivity.class));
            }
        });
        findViewById(R.id.tab_housing).setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, HousingActivity.class)));
        findViewById(R.id.tab_jobs).setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, JobsActivity.class)));
        findViewById(R.id.tab_profile).setOnClickListener(v -> {
            if (authManager.isLoggedIn()) {
                startActivity(new Intent(MainActivity.this, ProfileActivity.class));
            } else {
                startActivity(new Intent(MainActivity.this, LoginActivity.class));
            }
        });
    }
}
