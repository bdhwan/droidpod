package me.hyunseob.droidpod;

import org.json.JSONArray;
import org.json.JSONObject;

/** JSON envelope for adb ContentProvider results (Mobilerun Portal-compatible shape). */
final class DeviceApiResponse {
    final String json;

    private DeviceApiResponse(String json) {
        this.json = json;
    }

    static DeviceApiResponse success(Object result) throws Exception {
        JSONObject o = new JSONObject();
        o.put("status", "success");
        o.put("result", result);
        return new DeviceApiResponse(o.toString());
    }

    static DeviceApiResponse successObject(JSONObject result) throws Exception {
        JSONObject o = new JSONObject();
        o.put("status", "success");
        o.put("result", result);
        return new DeviceApiResponse(o.toString());
    }

    static DeviceApiResponse successArray(JSONArray result) throws Exception {
        JSONObject o = new JSONObject();
        o.put("status", "success");
        o.put("result", result);
        return new DeviceApiResponse(o.toString());
    }

    static DeviceApiResponse error(String message) throws Exception {
        JSONObject o = new JSONObject();
        o.put("status", "error");
        o.put("error", message);
        return new DeviceApiResponse(o.toString());
    }
}