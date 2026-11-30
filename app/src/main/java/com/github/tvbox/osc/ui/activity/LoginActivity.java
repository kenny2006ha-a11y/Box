package com.github.tvbox.osc.ui.activity;

import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import com.github.tvbox.osc.R;
import com.github.tvbox.osc.base.BaseActivity;
import com.github.tvbox.osc.util.MemberApi;

/**
 * 账号登录/注册 (member-v1)
 * 登录为强制: 未登录不能进首页; 按返回键不关闭登录页, 必须登录或注册成功
 */
public class LoginActivity extends BaseActivity {
    private EditText etUsername;
    private EditText etPassword;
    private TextView tvTip;
    private Button btnLogin;
    private Button btnRegister;

    @Override
    protected int getLayoutResID() {
        return R.layout.activity_login;
    }

    @Override
    protected void init() {
        etUsername = findViewById(R.id.etUsername);
        etPassword = findViewById(R.id.etPassword);
        tvTip = findViewById(R.id.tvTip);
        btnLogin = findViewById(R.id.btnLogin);
        btnRegister = findViewById(R.id.btnRegister);
        etUsername.requestFocus();
        btnLogin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                doLogin();
            }
        });
        btnRegister.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                doRegister();
            }
        });
    }

    @Override
    public void onBackPressed() {
        // 强制登录: 返回键不关闭登录页, 提示后停留在登录页
        Toast.makeText(this, "请先登录或注册账号", Toast.LENGTH_SHORT).show();
    }

    private void doLogin() {
        String username = etUsername.getText().toString().trim();
        String password = etPassword.getText().toString().trim();
        if (username.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "请输入账号和密码", Toast.LENGTH_SHORT).show();
            return;
        }
        setLoading(true);
        MemberApi.login(username, password, new MemberApi.MemberCallback() {
            @Override
            public void onSuccess(MemberApi.UserInfo user, String msg) {
                setLoading(false);
                Toast.makeText(LoginActivity.this, "登录成功", Toast.LENGTH_SHORT).show();
                setResult(RESULT_OK);
                finish();
            }

            @Override
            public void onError(String msg) {
                setLoading(false);
                tvTip.setText(msg);
                Toast.makeText(LoginActivity.this, msg, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void doRegister() {
        String username = etUsername.getText().toString().trim();
        String password = etPassword.getText().toString().trim();
        if (username.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "请输入账号和密码", Toast.LENGTH_SHORT).show();
            return;
        }
        if (username.length() < 3 || password.length() < 4) {
            Toast.makeText(this, "账号至少3位, 密码至少4位", Toast.LENGTH_SHORT).show();
            return;
        }
        setLoading(true);
        MemberApi.register(username, password, new MemberApi.MemberCallback() {
            @Override
            public void onSuccess(MemberApi.UserInfo user, String msg) {
                setLoading(false);
                Toast.makeText(LoginActivity.this, "注册成功, 已自动登录", Toast.LENGTH_SHORT).show();
                setResult(RESULT_OK);
                finish();
            }

            @Override
            public void onError(String msg) {
                setLoading(false);
                tvTip.setText(msg);
                Toast.makeText(LoginActivity.this, msg, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setLoading(boolean loading) {
        btnLogin.setEnabled(!loading);
        btnRegister.setEnabled(!loading);
    }
}
