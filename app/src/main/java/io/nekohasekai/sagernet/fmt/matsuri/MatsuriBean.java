package io.nekohasekai.sagernet.fmt.matsuri;

import androidx.annotation.NonNull;
import com.esotericsoftware.kryo.io.ByteBufferInput;
import com.esotericsoftware.kryo.io.ByteBufferOutput;

import com.google.gson.JsonObject;
import io.nekohasekai.sagernet.fmt.AbstractBean;
import io.nekohasekai.sagernet.fmt.KryoConverters;
import io.nekohasekai.sagernet.fmt.Serializable;
import io.nekohasekai.sagernet.ktx.JsonKt;
import io.nekohasekai.sagernet.ktx.Logs;
import io.nekohasekai.sagernet.plugin.MatsuriPluginManager;
import io.nekohasekai.sagernet.plugin.MatsuriPluginManager.Protocol;
import org.jetbrains.annotations.NotNull;

public class MatsuriBean extends AbstractBean {

    public static final Serializable.CREATOR<MatsuriBean> CREATOR = new Serializable.CREATOR<MatsuriBean>() {
        @NonNull
        @Override
        public MatsuriBean newInstance() {
            return new MatsuriBean();
        }

        @Override
        public MatsuriBean[] newArray(int size) {
            return new MatsuriBean[size];
        }
    };

    public JsonObject allConfig = null;
    public String plgId;
    public String protocolId;
    public JsonObject sharedStorage = new JsonObject();

    @NotNull
    public static JsonObject tryParseJSON(String input) {
        JsonObject ret;
        try {
            ret = JsonKt.parseJson(input, true).getAsJsonObject();
        } catch (Exception e) {
            ret = new JsonObject();
            Logs.INSTANCE.e(e.toString());
        }
        return ret;
    }

    @Override
    public void initializeDefaultValues() {
        super.initializeDefaultValues();
        if (protocolId == null) protocolId = "";
        if (plgId == null) plgId = "moe.matsuri.plugin.donotexist";
    }

    @Override
    public void serialize(ByteBufferOutput output) {
        output.writeInt(0);
        super.serialize(output);
        output.writeString(plgId);
        output.writeString(protocolId);
        output.writeString(sharedStorage.toString());
    }

    @Override
    public void deserialize(ByteBufferInput input) {
        int version = input.readInt();
        super.deserialize(input);
        plgId = input.readString();
        protocolId = input.readString();
        sharedStorage = tryParseJSON(input.readString());
    }

    public String displayType() {
        Protocol p = MatsuriPluginManager.INSTANCE.findProtocol(protocolId);
        if (p == null) return "Unknown";
        return p.getProtocolId();
    }

    private boolean getProtocolBoolean(String key) {
        Protocol p = MatsuriPluginManager.INSTANCE.findProtocol(protocolId);
        if (p == null) return false;
        Boolean value = JsonKt.getBoolean(p.getProtocolConfig(), key, false);
        return value != null && value;
    }

    @Override
    public boolean canMapping() {
        return getProtocolBoolean("canMapping");
    }

    @Override
    public boolean needBypassRootUID() {
        return getProtocolBoolean("needBypassRootUid");
    }

    public boolean canTCPing() {
        return getProtocolBoolean("canTCPing");
    }

    @NotNull
    @Override
    public MatsuriBean clone() {
        return KryoConverters.deserialize(new MatsuriBean(), KryoConverters.serialize(this));
    }
}
