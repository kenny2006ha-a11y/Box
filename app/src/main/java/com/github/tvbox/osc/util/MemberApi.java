package com.github.tvbox.osc.util;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.lzy.okgo.OkGo;
import com.lzy.okgo.callback.StringCallback;
import com.lzy.okgo.model.Response;
import com.orhanobut.hawk.Hawk;

/**
 * 会员/金豆/卡密后端接口 (member-v1)
 * 后端地址: http://104.156.150.220:8899
 * 注意: OkGo 的回调默认回到主线程, 可直接更新 UI
 */
public class MemberApi {
    public static final String BASE_URL = "http://104.156.150.220:8899";

    /** 会员价格表(金豆): 7/30/90/365天/永久 */
    public static final int[] VIP_DAYS = {7, 30, 90, 365, 36500};
    public static final int[] VIP_PRICES = {100, 300, 800, 3000, 10000};
    public static final String[] VIP_NAMES = {"7天", "30天", "90天", "365天", "永久"};

    public static class UserInfo {
        public String username = "";
        public int gold_beans = 0;
        public long vip_expire = 0; // epoch 秒, 0=未开通
        public String vip_expire_str = "";
        public boolean is_vip = false;
    }

    public interface MemberCallback {
        void onSuccess(UserInfo user, String msg);

        void onError(String msg);
    }

    public interface VipCallback {
        void onResult(boolean isVip);

        void onError(String msg);
    }

    public static String getToken() {
        String token = Hawk.get(HawkConfig.USER_TOKEN, "");
        return token == null ? "" : token;
    }

    public static String getUserName() {
        String name = Hawk.get(HawkConfig.USER_NAME, "");
        return name == null ? "" : name;
    }

    /** 本地缓存的会员是否仍有效(vip_expire 为 epoch 秒) */
    public static boolean isVipLocal() {
        long expire = Hawk.get(HawkConfig.VIP_EXPIRE, 0L);
        return expire > 0 && expire * 1000L > System.currentTimeMillis();
    }

    public static void saveUser(UserInfo user) {
        if (user == null) return;
        Hawk.put(HawkConfig.USER_NAME, user.username);
        Hawk.put(HawkConfig.GOLD_BEANS, user.gold_beans);
        Hawk.put(HawkConfig.VIP_EXPIRE, user.vip_expire);
    }

    public static void saveToken(String token) {
        Hawk.put(HawkConfig.USER_TOKEN, token == null ? "" : token);
    }

    public static void logout() {
        Hawk.delete(HawkConfig.USER_TOKEN);
        Hawk.delete(HawkConfig.USER_NAME);
        Hawk.delete(HawkConfig.VIP_EXPIRE);
        Hawk.delete(HawkConfig.GOLD_BEANS);
    }

    /** 本地未过期则直接放行, 否则向后端核实一次 */
    public static void ensureVip(final VipCallback cb) {
        String token = getToken();
        if (token.isEmpty()) {
            cb.onResult(false);
            return;
        }
        if (isVipLocal()) {
            cb.onResult(true);
            return;
        }
        verify(new MemberCallback() {
            @Override
            public void onSuccess(UserInfo user, String msg) {
                if (user != null && user.is_vip) {
                    Hawk.put(HawkConfig.VIP_EXPIRE, user.vip_expire);
                    Hawk.put(HawkConfig.GOLD_BEANS, user.gold_beans);
                    cb.onResult(true);
                } else {
                    cb.onResult(false);
                }
            }

            @Override
            public void onError(String msg) {
                cb.onError(msg);
            }
        });
    }

    public static void register(String username, String password, MemberCallback cb) {
        JsonObject body = new JsonObject();
        body.addProperty("username", username);
        body.addProperty("password", password);
        post("/api/register", body, cb);
    }

    public static void login(String username, String password, MemberCallback cb) {
        JsonObject body = new JsonObject();
        body.addProperty("username", username);
        body.addProperty("password", password);
        post("/api/login", body, cb);
    }

    public static void getMe(MemberCallback cb) {
        OkGo.<String>get(BASE_URL + "/api/me")
                .headers("X-Token", getToken())
                .execute(new StringCallback() {
                    @Override
                    public void onSuccess(Response<String> response) {
                        handleResponse(response.body(), cb);
                    }

                    @Override
                    public void onError(Response<String> response) {
                        cb.onError(parseError(response));
                    }
                });
    }

    public static void verify(MemberCallback cb) {
        OkGo.<String>get(BASE_URL + "/api/verify")
                .params("token", getToken())
                .execute(new StringCallback() {
                    @Override
                    public void onSuccess(Response<String> response) {
                        handleResponse(response.body(), cb);
                    }

                    @Override
                    public void onError(Response<String> response) {
                        cb.onError(parseError(response));
                    }
                });
    }

    public static void redeem(String code, MemberCallback cb) {
        JsonObject body = new JsonObject();
        body.addProperty("token", getToken());
        body.addProperty("code", code);
        post("/api/redeem", body, cb);
    }

    public static void buyVip(int days, MemberCallback cb) {
        JsonObject body = new JsonObject();
        body.addProperty("token", getToken());
        body.addProperty("days", days);
        post("/api/buy_vip", body, cb);
    }

    private static void post(String path, JsonObject body, final MemberCallback cb) {
        OkGo.<String>post(BASE_URL + path)
                .upJson(new Gson().toJson(body))
                .execute(new StringCallback() {
                    @Override
                    public void onSuccess(Response<String> response) {
                        handleResponse(response.body(), cb);
                    }

                    @Override
                    public void onError(Response<String> response) {
                        cb.onError(parseError(response));
                    }
                });
    }

    private static void handleResponse(String body, MemberCallback cb) {
        try {
            JsonObject root = JsonParser.parseString(body).getAsJsonObject();
            boolean ok = root.has("ok") && root.get("ok").getAsBoolean();
            if (!ok) {
                String err = "";
                if (root.has("error") && !root.get("error").isJsonNull()) err = root.get("error").getAsString();
                cb.onError(err.isEmpty() ? "请求失败" : err);
                return;
            }
            if (root.has("token") && !root.get("token").isJsonNull()) {
                saveToken(root.get("token").getAsString());
            }
            UserInfo user = parseUser(root);
            String msg = "";
            if (root.has("msg") && !root.get("msg").isJsonNull()) msg = root.get("msg").getAsString();
            // 只有带 user 对象的接口才回写本地账号信息(verify 接口不带 username, 不回写)
            if (root.has("user") && root.get("user").isJsonObject()) {
                saveUser(user);
            }
            cb.onSuccess(user, msg);
        } catch (Throwable th) {
            th.printStackTrace();
            cb.onError("解析失败");
        }
    }

    private static UserInfo parseUser(JsonObject root) {
        UserInfo user = new UserInfo();
        JsonObject u = root;
        if (root.has("user") && root.get("user").isJsonObject()) {
            u = root.getAsJsonObject("user");
        }
        if (u.has("username") && !u.get("username").isJsonNull()) user.username = u.get("username").getAsString();
        if (u.has("gold_beans") && !u.get("gold_beans").isJsonNull())
            user.gold_beans = u.get("gold_beans").getAsInt();
        if (u.has("vip_expire") && !u.get("vip_expire").isJsonNull())
            user.vip_expire = u.get("vip_expire").getAsLong();
        if (u.has("vip_expire_str") && !u.get("vip_expire_str").isJsonNull())
            user.vip_expire_str = u.get("vip_expire_str").getAsString();
        if (u.has("is_vip") && !u.get("is_vip").isJsonNull()) user.is_vip = u.get("is_vip").getAsBoolean();
        return user;
    }

    private static String parseError(Response<String> response) {
        try {
            String body = response.body();
            if (body != null && !body.isEmpty()) {
                JsonObject root = JsonParser.parseString(body).getAsJsonObject();
                if (root.has("error") && !root.get("error").isJsonNull()) {
                    return root.get("error").getAsString();
                }
            }
        } catch (Throwable th) {
            // ignore, fall through
        }
        if (response.getException() != null && response.getException().getMessage() != null) {
            return response.getException().getMessage();
        }
        return "网络错误";
    }
}
