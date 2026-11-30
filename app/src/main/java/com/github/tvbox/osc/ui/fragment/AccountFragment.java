package com.github.tvbox.osc.ui.fragment;

import android.content.Intent;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import com.github.tvbox.osc.R;
import com.github.tvbox.osc.base.BaseLazyFragment;
import com.github.tvbox.osc.ui.activity.LoginActivity;
import com.github.tvbox.osc.util.HawkConfig;
import com.github.tvbox.osc.util.MemberApi;
import com.orhanobut.hawk.Hawk;

/**
 * 账号/会员 (member-v1)
 * 展示用户名、会员到期、金豆余额; 兑换卡密; 用金豆购买会员; 登录/退出登录
 * 每次可见时从 /api/me 刷新一次
 */
public class AccountFragment extends BaseLazyFragment {
    private static final int REQUEST_LOGIN = 1002;

    private TextView tvUsername;
    private TextView tvVip;
    private TextView tvGold;
    private EditText etCard;
    private Button btnRedeem;
    private Button btnLogin;
    private Button btnLogout;
    private Button btnVip7;
    private Button btnVip30;
    private Button btnVip90;
    private Button btnVip365;
    private Button btnVipForever;

    public static AccountFragment newInstance() {
        return new AccountFragment().setArguments();
    }

    public AccountFragment setArguments() {
        return this;
    }

    @Override
    protected int getLayoutResID() {
        return R.layout.fragment_account;
    }

    @Override
    protected void init() {
        tvUsername = findViewById(R.id.tvUsername);
        tvVip = findViewById(R.id.tvVip);
        tvGold = findViewById(R.id.tvGold);
        etCard = findViewById(R.id.etCard);
        btnRedeem = findViewById(R.id.btnRedeem);
        btnLogin = findViewById(R.id.btnLogin);
        btnLogout = findViewById(R.id.btnLogout);
        btnVip7 = findViewById(R.id.btnVip7);
        btnVip30 = findViewById(R.id.btnVip30);
        btnVip90 = findViewById(R.id.btnVip90);
        btnVip365 = findViewById(R.id.btnVip365);
        btnVipForever = findViewById(R.id.btnVipForever);

        btnRedeem.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                doRedeem();
            }
        });
        btnLogin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivityForResult(new Intent(mContext, LoginActivity.class), REQUEST_LOGIN);
            }
        });
        btnLogout.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MemberApi.logout();
                Toast.makeText(mContext, "已退出登录", Toast.LENGTH_SHORT).show();
                refreshLocal();
            }
        });
        btnVip7.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                buyVip(7);
            }
        });
        btnVip30.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                buyVip(30);
            }
        });
        btnVip90.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                buyVip(90);
            }
        });
        btnVip365.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                buyVip(365);
            }
        });
        btnVipForever.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                buyVip(36500);
            }
        });
        refreshLocal();
    }

    @Override
    protected void onFragmentResume() {
        super.onFragmentResume();
        refreshFromServer();
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_LOGIN) {
            refreshFromServer();
        }
    }

    /** 先用本地 Hawk 缓存展示, 再从服务器刷新 */
    private void refreshLocal() {
        String token = MemberApi.getToken();
        boolean loggedIn = !token.isEmpty();
        String username = MemberApi.getUserName();
        tvUsername.setText(loggedIn ? ("账号: " + username) : "未登录");
        if (loggedIn) {
            long expire = Hawk.get(HawkConfig.VIP_EXPIRE, 0L);
            if (expire > 0 && expire * 1000L > System.currentTimeMillis()) {
                tvVip.setText("会员: 有效");
            } else if (expire > 0) {
                tvVip.setText("会员: 已过期");
            } else {
                tvVip.setText("会员: 未开通");
            }
            tvGold.setText("金豆: " + Hawk.get(HawkConfig.GOLD_BEANS, 0));
        } else {
            tvVip.setText("会员: 未开通");
            tvGold.setText("金豆: 0");
        }
        btnLogin.setVisibility(loggedIn ? View.GONE : View.VISIBLE);
        btnLogout.setVisibility(loggedIn ? View.VISIBLE : View.GONE);
        setActionsEnabled(loggedIn);
    }

    private void refreshFromServer() {
        if (MemberApi.getToken().isEmpty()) {
            refreshLocal();
            return;
        }
        MemberApi.getMe(new MemberApi.MemberCallback() {
            @Override
            public void onSuccess(MemberApi.UserInfo user, String msg) {
                if (tvUsername == null) return;
                tvUsername.setText("账号: " + user.username);
                if (user.is_vip && user.vip_expire_str != null && !user.vip_expire_str.isEmpty()) {
                    tvVip.setText("会员: 到期 " + user.vip_expire_str);
                } else {
                    tvVip.setText("会员: 未开通");
                }
                tvGold.setText("金豆: " + user.gold_beans);
                btnLogin.setVisibility(View.GONE);
                btnLogout.setVisibility(View.VISIBLE);
                setActionsEnabled(true);
            }

            @Override
            public void onError(String msg) {
                // token 失效等情况: 回落到本地展示, 不弹错
                refreshLocal();
            }
        });
    }

    private void setActionsEnabled(boolean enabled) {
        btnRedeem.setEnabled(enabled);
        btnVip7.setEnabled(enabled);
        btnVip30.setEnabled(enabled);
        btnVip90.setEnabled(enabled);
        btnVip365.setEnabled(enabled);
        btnVipForever.setEnabled(enabled);
        etCard.setEnabled(enabled);
    }

    private void doRedeem() {
        if (MemberApi.getToken().isEmpty()) {
            Toast.makeText(mContext, "请先登录", Toast.LENGTH_SHORT).show();
            return;
        }
        String code = etCard.getText().toString().trim();
        if (code.isEmpty()) {
            Toast.makeText(mContext, "请输入卡密", Toast.LENGTH_SHORT).show();
            return;
        }
        btnRedeem.setEnabled(false);
        MemberApi.redeem(code, new MemberApi.MemberCallback() {
            @Override
            public void onSuccess(MemberApi.UserInfo user, String msg) {
                btnRedeem.setEnabled(true);
                etCard.setText("");
                Toast.makeText(mContext, msg.isEmpty() ? "兑换成功" : msg, Toast.LENGTH_SHORT).show();
                refreshLocal();
                refreshFromServer();
            }

            @Override
            public void onError(String msg) {
                btnRedeem.setEnabled(true);
                Toast.makeText(mContext, msg, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void buyVip(final int days) {
        if (MemberApi.getToken().isEmpty()) {
            Toast.makeText(mContext, "请先登录", Toast.LENGTH_SHORT).show();
            return;
        }
        setActionsEnabled(false);
        MemberApi.buyVip(days, new MemberApi.MemberCallback() {
            @Override
            public void onSuccess(MemberApi.UserInfo user, String msg) {
                setActionsEnabled(true);
                Toast.makeText(mContext, msg.isEmpty() ? "购买成功" : msg, Toast.LENGTH_SHORT).show();
                refreshLocal();
                refreshFromServer();
            }

            @Override
            public void onError(String msg) {
                setActionsEnabled(true);
                Toast.makeText(mContext, msg, Toast.LENGTH_SHORT).show();
            }
        });
    }
}
