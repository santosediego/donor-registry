package com.santosediego.donorregistry.auth.services;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.util.HexFormat;

/**
 * The key under which the login limit counts an address. One IPv6 user usually owns a whole /64,
 * so the addresses of a /64 are one key.
 */
public final class ClientAddress {

	private static final String UNKNOWN = "unknown";
	private static final int IPV6_PREFIX_BYTES = 8;

	private ClientAddress() {
	}

	/** Never resolves names. Anything that is not an IP literal shares one key. */
	public static String key(String remoteAddress) {
		if (remoteAddress == null) {
			return UNKNOWN;
		}
		InetAddress address;
		try {
			address = InetAddress.ofLiteral(remoteAddress);
		} catch (IllegalArgumentException e) {
			return UNKNOWN;
		}
		if (address instanceof Inet6Address) {
			return HexFormat.of().formatHex(address.getAddress(), 0, IPV6_PREFIX_BYTES)
					.replaceAll("(.{4})(?!$)", "$1:") + "::/64";
		}
		return address.getHostAddress();
	}
}
