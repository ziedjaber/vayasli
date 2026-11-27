package com.example.vayasli;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class PremiumActivity extends AppCompatActivity {

    private TextView toggleMonthly, toggleAnnual, tvPrice;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AuthManager authManager = AuthManager.getInstance(this);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_premium);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.premium_root), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        toggleMonthly = findViewById(R.id.toggle_monthly);
        toggleAnnual = findViewById(R.id.toggle_annual);
        tvPrice = findViewById(R.id.tv_premium_price);

        toggleMonthly.setOnClickListener(v -> selectBilling(false));
        toggleAnnual.setOnClickListener(v -> selectBilling(true));

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        findViewById(R.id.btn_subscribe_premium).setOnClickListener(v -> {
            authManager.upgradeCurrentUserToPremium();
            Toast.makeText(this, "Abonnement Premium Vayasli activé !", Toast.LENGTH_LONG).show();
            startActivity(new Intent(this, ProfileActivity.class));
            finish();
        });

        findViewById(R.id.nav_home).setOnClickListener(v ->
                startActivity(new Intent(this, DashboardActivity.class)));
        findViewById(R.id.nav_housing).setOnClickListener(v ->
                startActivity(new Intent(this, HousingActivity.class)));
        findViewById(R.id.nav_jobs).setOnClickListener(v ->
                startActivity(new Intent(this, JobsActivity.class)));
        findViewById(R.id.nav_profile).setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));
    }

    private void selectBilling(boolean annual) {
        int primary = ContextCompat.getColor(this, R.color.primary);
        int muted = ContextCompat.getColor(this, R.color.text_slate_600);

        if (annual) {
            toggleAnnual.setBackground(ContextCompat.getDrawable(this, R.drawable.bg_card_white));
            toggleAnnual.setTextColor(primary);
            toggleMonthly.setBackground(null);
            toggleMonthly.setTextColor(muted);
            tvPrice.setText("14,99€");
        } else {
            toggleMonthly.setBackground(ContextCompat.getDrawable(this, R.drawable.bg_card_white));
            toggleMonthly.setTextColor(primary);
            toggleAnnual.setBackground(null);
            toggleAnnual.setTextColor(muted);
            tvPrice.setText("18,99€");
        }
    }
}
