package com.example.myapplication;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;

import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LoginActivity extends AppCompatActivity {

    private EditText editTextUsername;
    private EditText editTextPassword;
    private CheckBox checkBoxRememberMe;
    private Button buttonLogin;
    private Button buttonBiometricLogin;
    private Button buttonRegisterPaid;
    private Button buttonRegisterTrial;

    private SharedPreferences loginPreferences;
    private Executor executor;
    private BiometricPrompt biometricPrompt;
    private BiometricPrompt.PromptInfo promptInfo;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        initializeUI();
        setupBiometrics();

        loginPreferences = getSharedPreferences("loginPrefs", MODE_PRIVATE);
        loadPreferences();

        buttonLogin.setOnClickListener(v -> login());
        buttonBiometricLogin.setOnClickListener(v -> biometricPrompt.authenticate(promptInfo));
        buttonRegisterPaid.setOnClickListener(v -> openRegistration(false));
        buttonRegisterTrial.setOnClickListener(v -> openRegistration(true));
    }

    private void initializeUI() {
        editTextUsername = findViewById(R.id.editTextUsername);
        editTextPassword = findViewById(R.id.editTextPassword);
        checkBoxRememberMe = findViewById(R.id.checkBoxRememberMe);
        buttonLogin = findViewById(R.id.buttonLogin);
        buttonBiometricLogin = findViewById(R.id.buttonBiometricLogin);
        buttonRegisterPaid = findViewById(R.id.buttonRegisterPaid);
        buttonRegisterTrial = findViewById(R.id.buttonRegisterTrial);
    }

    private void openRegistration(boolean isTrial) {
        Intent intent = new Intent(this, RegisterActivity.class);
        intent.putExtra("IS_TRIAL", isTrial);
        startActivity(intent);
    }

    private void setupBiometrics() {
        executor = ContextCompat.getMainExecutor(this);
        biometricPrompt = new BiometricPrompt(this, executor, new BiometricPrompt.AuthenticationCallback() {
            @Override
            public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {
                super.onAuthenticationSucceeded(result);
                Toast.makeText(getApplicationContext(), "Authentication succeeded!", Toast.LENGTH_SHORT).show();
                editTextUsername.setText(loginPreferences.getString("username", ""));
                editTextPassword.setText(loginPreferences.getString("password", ""));
                login();
            }
        });

        promptInfo = new BiometricPrompt.PromptInfo.Builder()
                .setTitle("Biometric login for your app")
                .setSubtitle("Log in using your biometric credential")
                .setNegativeButtonText("Use account password")
                .build();

        BiometricManager biometricManager = BiometricManager.from(this);
        if (biometricManager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) != BiometricManager.BIOMETRIC_SUCCESS) {
            buttonBiometricLogin.setVisibility(Button.GONE);
        }
    }

    private void loadPreferences() {
        if (loginPreferences.getBoolean("rememberMe", false)) {
            editTextUsername.setText(loginPreferences.getString("username", ""));
            editTextPassword.setText(loginPreferences.getString("password", ""));
            checkBoxRememberMe.setChecked(true);
        }
    }

    private void login() {
        String username = editTextUsername.getText().toString().trim();
        String password = editTextPassword.getText().toString().trim();

        if (username.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Please enter username and password", Toast.LENGTH_SHORT).show();
            return;
        }

        AppDatabase db = AppDatabase.getDatabase(this);
        UserDao userDao = db.userDao();
        ExecutorService executorService = Executors.newSingleThreadExecutor();

        executorService.execute(() -> {
            User user = userDao.findByUsername(username);
            if (user != null && user.password.equals(password)) {
                Company company = db.companyDao().findByName(user.teamId);

                SharedPreferences.Editor editor = loginPreferences.edit();
                editor.putBoolean("isLoggedIn", true);
                editor.putString("username", user.username);
                editor.putBoolean("isAdmin", user.isAdmin);
                editor.putString("teamId", user.teamId);
                if(company != null){
                    editor.putString("companyName", company.name);
                    editor.putString("logoUri", company.logoUri);
                }

                if (checkBoxRememberMe.isChecked()) {
                    editor.putString("password", password);
                    editor.putBoolean("rememberMe", true);
                } else {
                    editor.remove("password");
                    editor.remove("rememberMe");
                }
                editor.apply();

                startActivity(new Intent(LoginActivity.this, MainActivity.class));
                finish();
            } else {
                runOnUiThread(() -> Toast.makeText(LoginActivity.this, "Invalid credentials", Toast.LENGTH_SHORT).show());
            }
        });
    }
}
