package com.gytv.tv;

import android.content.Context;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.List;

/**
 * 获取电视在当前局域网中的 IPv4 地址（用于生成手机扫码地址，无需额外权限）。
 */
final class LanAddress {

    private LanAddress() {
    }

    static String find(Context context) {
        final List<String> candidates = new ArrayList<String>();
        final List<String> preferred = new ArrayList<String>();
        final List<String> others = new ArrayList<String>();
        try {
            Enumeration<NetworkInterface> ifaces = NetworkInterface.getNetworkInterfaces();
            if (ifaces != null) {
                for (NetworkInterface ni : Collections.list(ifaces)) {
                    try {
                        if (!ni.isUp() || ni.isLoopback()) {
                            continue;
                        }
                    } catch (Exception ignored) {
                        continue;
                    }
                    String name = ni.getName() == null ? "" : ni.getName().toLowerCase();
                    Enumeration<InetAddress> addrs = ni.getInetAddresses();
                    while (addrs != null && addrs.hasMoreElements()) {
                        InetAddress addr = addrs.nextElement();
                        if (!(addr instanceof Inet4Address) || addr.isLoopbackAddress()) {
                            continue;
                        }
                        String ip = addr.getHostAddress();
                        if (ip == null || ip.length() == 0) {
                            continue;
                        }
                        boolean isPreferred = name.startsWith("wlan") || name.startsWith("eth")
                                || name.startsWith("en") || name.startsWith("ap") || name.startsWith("swlan");
                        boolean siteLocal = addr.isSiteLocalAddress();
                        if (isPreferred && siteLocal) {
                            preferred.add(ip);
                        } else if (siteLocal || isPreferred) {
                            candidates.add(ip);
                        } else {
                            others.add(ip);
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
        if (!preferred.isEmpty()) {
            return preferred.get(0);
        }
        if (!candidates.isEmpty()) {
            return candidates.get(0);
        }
        if (!others.isEmpty()) {
            return others.get(0);
        }
        return "";
    }
}
