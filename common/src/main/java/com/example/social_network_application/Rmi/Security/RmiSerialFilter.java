package com.example.social_network_application.Rmi.Security;

import com.example.social_network_application.Rmi.Api.ClientCallback;

import java.io.ObjectInputFilter;
import java.lang.reflect.Proxy;
import java.rmi.server.RemoteObject;
import java.rmi.server.RemoteObjectInvocationHandler;
import java.util.Set;

/**
 * Bộ lọc ObjectInputFilter chặt chẽ cho Java RMI.
 * Chỉ cho phép String, các DTO trong Rmi.Dto, List chuẩn và byte[] đúng giới hạn kích thước.
 */
public final class RmiSerialFilter {
    private static final String DTO_PACKAGE_PREFIX = "com.example.social_network_application.Rmi.Dto.";
    private static final long MAX_DEPTH = 10;
    private static final long MAX_REFS = 50_000;
    private static final long MAX_STREAM_BYTES = 15_000_000;

    private static final long AUTH_MEDIA_MAX_BYTE_ARRAY = 6_000_000;
    private static final long CHAT_MAX_BYTE_ARRAY = 11_000_000;

    private static final Set<String> ALLOWED_STD_CLASSES = Set.of(
            "java.lang.String",
            "java.lang.Boolean",
            "java.lang.Integer",
            "java.lang.Long",
            "java.lang.Record",
            "java.lang.Object",
            "java.util.ArrayList",
            "java.util.CollSer",
            "java.util.Collections$EmptyList",
            "java.util.Collections$SingletonList",
            "java.util.ImmutableCollections$List12",
            "java.util.ImmutableCollections$ListN"
    );

    private RmiSerialFilter() {
    }

    public static ObjectInputFilter authFilter() {
        return createFilter(AUTH_MEDIA_MAX_BYTE_ARRAY, false);
    }

    public static ObjectInputFilter mediaFilter() {
        return createFilter(AUTH_MEDIA_MAX_BYTE_ARRAY, false);
    }

    public static ObjectInputFilter chatFilter() {
        return createFilter(CHAT_MAX_BYTE_ARRAY, true);
    }

    public static ObjectInputFilter callbackFilter() {
        return createFilter(CHAT_MAX_BYTE_ARRAY, false);
    }

    private static ObjectInputFilter createFilter(long maxByteArrayLength, boolean allowClientCallbackStub) {
        return info -> {
            if (info.depth() > MAX_DEPTH || info.references() > MAX_REFS || info.streamBytes() > MAX_STREAM_BYTES) {
                return ObjectInputFilter.Status.REJECTED;
            }
            Class<?> clazz = info.serialClass();
            if (clazz == null) {
                return ObjectInputFilter.Status.UNDECIDED;
            }
            if (clazz.isArray()) {
                long len = info.arrayLength();
                if (clazz == byte[].class) {
                    return (len < 0 || len <= maxByteArrayLength)
                            ? ObjectInputFilter.Status.ALLOWED
                            : ObjectInputFilter.Status.REJECTED;
                }
                if (clazz == Object[].class) {
                    return (len < 0 || len <= MAX_REFS)
                            ? ObjectInputFilter.Status.ALLOWED
                            : ObjectInputFilter.Status.REJECTED;
                }
                return ObjectInputFilter.Status.REJECTED;
            }

            if (allowClientCallbackStub && isAllowedCallbackStubClass(clazz)) {
                return ObjectInputFilter.Status.ALLOWED;
            }

            String name = clazz.getName();
            if (ALLOWED_STD_CLASSES.contains(name)) {
                return ObjectInputFilter.Status.ALLOWED;
            }
            if (name.startsWith(DTO_PACKAGE_PREFIX) && !Proxy.isProxyClass(clazz)) {
                return ObjectInputFilter.Status.ALLOWED;
            }
            return ObjectInputFilter.Status.REJECTED;
        };
    }

    private static boolean isAllowedCallbackStubClass(Class<?> clazz) {
        if (Proxy.isProxyClass(clazz)) {
            Class<?>[] interfaces = clazz.getInterfaces();
            for (Class<?> iface : interfaces) {
                if (iface == ClientCallback.class) {
                    return true;
                }
            }
            return false;
        }
        return clazz == ClientCallback.class
                || clazz == RemoteObjectInvocationHandler.class
                || clazz == RemoteObject.class
                || clazz == java.lang.reflect.Proxy.class
                || clazz == TimeoutRMIClientSocketFactory.class;
    }
}
