package com.example.myapplication;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import java.util.Calendar;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class RegisterActivity extends AppCompatActivity {

    private EditText editTextCompanyName;
    private EditText editTextAdminUsername;
    private EditText editTextAdminPassword;
    private ImageView imageViewLogoPreview;
    private Button buttonSelectLogo;
    private Button buttonStartRegistration;

    private AppDatabase db;
    private ExecutorService executorService;
    private Uri selectedLogoUri;
    private boolean isTrial;

    private final ActivityResultLauncher<String> requestPermissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    openGallery();
                }
            });

    private final ActivityResultLauncher<Intent> pickImageLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    selectedLogoUri = result.getData().getData();
                    imageViewLogoPreview.setImageURI(selectedLogoUri);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        db = AppDatabase.getDatabase(this);
        executorService = Executors.newSingleThreadExecutor();

        isTrial = getIntent().getBooleanExtra("IS_TRIAL", false);

        initializeUI();

        if (isTrial) {
            buttonStartRegistration.setText("بدء التجربة المجانية (7 أيام)");
        } else {
            buttonStartRegistration.setText("تسجيل الاشتراك السنوي");
        }

        buttonSelectLogo.setOnClickListener(v -> checkPermissionAndOpenGallery());
        buttonStartRegistration.setOnClickListener(v -> registerCompany());
    }

    private void initializeUI() {
        editTextCompanyName = findViewById(R.id.editTextCompanyName);
        editTextAdminUsername = findViewById(R.id.editTextAdminUsername);
        editTextAdminPassword = findViewById(R.id.editTextAdminPassword);
        imageViewLogoPreview = findViewById(R.id.imageViewLogoPreview);
        buttonSelectLogo = findViewById(R.id.buttonSelectLogo);
        buttonStartRegistration = findViewById(R.id.buttonStartRegistration);
    }

    private void checkPermissionAndOpenGallery() {
        String permission = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                ? Manifest.permission.READ_MEDIA_IMAGES
                : Manifest.permission.READ_EXTERNAL_STORAGE;

        if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) {
            openGallery();
        } else {
            requestPermissionLauncher.launch(permission);
        }
    }

    private void openGallery() {
        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        pickImageLauncher.launch(intent);
    }

    private void registerCompany() {
        String companyName = editTextCompanyName.getText().toString().trim();
        String adminUsername = editTextAdminUsername.getText().toString().trim();
        String adminPassword = editTextAdminPassword.getText().toString().trim();

        if (companyName.isEmpty() || adminUsername.isEmpty() || adminPassword.isEmpty()) {
            Toast.makeText(this, "الرجاء ملء جميع الحقول", Toast.LENGTH_SHORT).show();
            return;
        }

        executorService.execute(() -> {
            if (db.companyDao().findByName(companyName) != null || db.userDao().findByUsername(adminUsername) != null) {
                runOnUiThread(() -> Toast.makeText(this, "اسم الشركة أو المدير موجود بالفعل", Toast.LENGTH_SHORT).show());
                return;
            }

            Company newCompany = new Company();
            newCompany.name = companyName;
            newCompany.logoUri = (selectedLogoUri != null) ? selectedLogoUri.toString() : null;

            Calendar calendar = Calendar.getInstance();
            if (isTrial) {
                calendar.add(Calendar.DAY_OF_YEAR, 7);
            } else {
                calendar.add(Calendar.YEAR, 1);
            }
            newCompany.subscriptionExpiryDate = calendar.getTimeInMillis();
            long companyId = db.companyDao().insert(newCompany);

            User admin = new User();
            admin.username = adminUsername;
            admin.password = adminPassword;
            admin.isAdmin = true;
            admin.teamId = String.valueOf(companyId);
            db.userDao().insert(admin);

            runOnUiThread(() -> {
                Toast.makeText(this, "تم تسجيل الشركة بنجاح!", Toast.LENGTH_LONG).show();
                autoLogin(adminUsername, admin.isAdmin, admin.teamId, companyName, newCompany.logoUri);
            });
        });
    }

    private void autoLogin(String username, boolean isAdmin, String teamId, String companyName, String logoUri) {
        SharedPreferences prefs = getSharedPreferences("loginPrefs", MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();
        editor.putBoolean("isLoggedIn", true);
        editor.putString("username", username);
        editor.putBoolean("isAdmin", isAdmin);
        editor.putString("teamId", teamId);
        editor.putString("companyName", companyName);
        editor.putString("logoUri", logoUri);
        editor.apply();

        startActivity(new Intent(RegisterActivity.this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }
}
