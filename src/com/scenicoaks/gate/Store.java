package com.scenicoaks.gate;

import android.content.Context;
import android.content.SharedPreferences;

/** Thin wrapper over SharedPreferences for the gate config. */
public class Store {
    private static final String PREFS = "gate_store";
    private final SharedPreferences sp;

    public Store(Context ctx) {
        sp = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public boolean isLoggedIn() {
        return !getToken().isEmpty() && !getHostId().isEmpty();
    }

    public String getEmail()       { return sp.getString("email", ""); }
    public String getToken()       { return sp.getString("token", ""); }
    public String getUserId()      { return sp.getString("userId", ""); }
    public String getHostId()      { return sp.getString("hostId", ""); }
    public String getCommunityId() { return sp.getString("communityId", ""); }
    public String getGatesJson()   { return sp.getString("gates", "[]"); }
    public int getDefaultGateId()  { return sp.getInt("defaultGateId", -1); }
    public String getDefaultGateName() { return sp.getString("defaultGateName", "Gate"); }

    public void setEmail(String v) { sp.edit().putString("email", v).apply(); }
    public void setToken(String v) { sp.edit().putString("token", v).apply(); }

    public void setSession(String token, String userId) {
        sp.edit().putString("token", token).putString("userId", userId).apply();
    }

    public void setAccount(String hostId, String communityId, String gatesJson) {
        sp.edit().putString("hostId", hostId)
                 .putString("communityId", communityId)
                 .putString("gates", gatesJson).apply();
    }

    public void setDefaultGate(int gateId, String name) {
        sp.edit().putInt("defaultGateId", gateId).putString("defaultGateName", name).apply();
    }

    public void clear() { sp.edit().clear().apply(); }
}
