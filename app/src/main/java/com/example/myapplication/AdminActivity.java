package com.example.myapplication;

import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.MenuItem;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AdminActivity extends AppCompatActivity implements PopupMenu.OnMenuItemClickListener {

    private EditText editTextNewUsername;
    private EditText editTextNewPassword;
    private SwitchCompat switchIsAdmin;
    private Button buttonAddUser;
    private ListView listViewUsers;

    private UserDao userDao;
    private ExecutorService executorService;
    private Handler handler;
    private ArrayAdapter<String> userAdapter;
    private List<User> userList = new ArrayList<>();
    private User selectedUser;
    private String currentAdminUsername;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin);

        SharedPreferences prefs = getSharedPreferences("loginPrefs", MODE_PRIVATE);
        currentAdminUsername = prefs.getString("username", "");

        AppDatabase db = AppDatabase.getDatabase(this);
        userDao = db.userDao();
        executorService = Executors.newSingleThreadExecutor();
        handler = new Handler(Looper.getMainLooper());

        initializeUI();
        setupUserList();

        buttonAddUser.setOnClickListener(v -> addUser());
        listViewUsers.setOnItemClickListener((parent, view, position, id) -> {
            selectedUser = userList.get(position);
            showPopupMenu(view);
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadUsers();
    }

    private void initializeUI() {
        editTextNewUsername = findViewById(R.id.editTextNewUsername);
        editTextNewPassword = findViewById(R.id.editTextNewPassword);
        switchIsAdmin = findViewById(R.id.switchIsAdmin);
        buttonAddUser = findViewById(R.id.buttonAddUser);
        listViewUsers = findViewById(R.id.listViewUsers);
    }

    private void setupUserList() {
        userAdapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, new ArrayList<>());
        listViewUsers.setAdapter(userAdapter);
    }

    private void loadUsers() {
        executorService.execute(() -> {
            userList = userDao.getAllUsers();
            handler.post(() -> {
                List<String> userStrings = new ArrayList<>();
                for (User user : userList) {
                    userStrings.add(user.username + (user.isAdmin ? " (Admin)" : ""));
                }
                userAdapter.clear();
                userAdapter.addAll(userStrings);
                userAdapter.notifyDataSetChanged();
            });
        });
    }

    private void addUser() {
        String username = editTextNewUsername.getText().toString().trim();
        String password = editTextNewPassword.getText().toString().trim();
        boolean isAdmin = switchIsAdmin.isChecked();

        if (username.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show();
            return;
        }

        User newUser = new User();
        newUser.username = username;
        newUser.password = password;
        newUser.isAdmin = isAdmin;
        newUser.teamId = "default_company"; // Match the default teamId

        executorService.execute(() -> {
            if (userDao.findByUsername(username) != null) {
                runOnUiThread(() -> Toast.makeText(AdminActivity.this, "Username already exists", Toast.LENGTH_SHORT).show());
                return;
            }
            userDao.insert(newUser);
            runOnUiThread(() -> {
                Toast.makeText(AdminActivity.this, "User added successfully", Toast.LENGTH_SHORT).show();
                editTextNewUsername.setText("");
                editTextNewPassword.setText("");
                switchIsAdmin.setChecked(false);
                loadUsers();
            });
        });
    }

    private void showPopupMenu(View view) {
        PopupMenu popup = new PopupMenu(this, view);
        popup.setOnMenuItemClickListener(this);
        popup.inflate(R.menu.user_options_menu);
        popup.show();
    }

    @Override
    public boolean onMenuItemClick(MenuItem item) {
        if (selectedUser.username.equals(currentAdminUsername)) {
            Toast.makeText(this, "لا يمكن تعديل المستخدم المدير الحالي", Toast.LENGTH_SHORT).show();
            return true; // Prevent admin from editing themselves
        }

        int itemId = item.getItemId();
        if (itemId == R.id.option_change_password) {
            showChangePasswordDialog();
            return true;
        } else if (itemId == R.id.option_toggle_admin) {
            toggleAdminStatus();
            return true;
        } else if (itemId == R.id.option_delete_user) {
            showDeleteUserConfirmationDialog();
            return true;
        }
        return false;
    }

    private void showChangePasswordDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("تغيير كلمة سر " + selectedUser.username);

        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        input.setHint("كلمة المرور الجديدة");
        builder.setView(input);

        builder.setPositiveButton("حفظ", (dialog, which) -> {
            String newPassword = input.getText().toString().trim();
            if (!newPassword.isEmpty()) {
                selectedUser.password = newPassword;
                updateUser(selectedUser);
            }
        });
        builder.setNegativeButton("إلغاء", (dialog, which) -> dialog.cancel());
        builder.show();
    }

    private void toggleAdminStatus() {
        selectedUser.isAdmin = !selectedUser.isAdmin;
        updateUser(selectedUser);
    }

    private void showDeleteUserConfirmationDialog() {
        new AlertDialog.Builder(this)
                .setTitle("حذف مستخدم")
                .setMessage("هل أنت متأكد أنك تريد حذف " + selectedUser.username + "؟ هذا الإجراء لا يمكن التراجع عنه.")
                .setPositiveButton("حذف", (dialog, which) -> deleteUser(selectedUser))
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void updateUser(User user) {
        executorService.execute(() -> {
            userDao.update(user);
            handler.post(this::loadUsers);
        });
    }

    private void deleteUser(User user) {
        executorService.execute(() -> {
            userDao.delete(user);
            handler.post(this::loadUsers);
        });
    }
}
