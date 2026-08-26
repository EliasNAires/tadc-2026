package tacs.backend.infrastructure.weather;

import java.math.BigDecimal;

/**
 * Geohash encoder (precision 5 ≈ 5 km) for weather cache keys (ADR-020).
 */
public final class Geohash {

	private static final String BASE32 = "0123456789bcdefghjkmnpqrstuvwxyz";

	private Geohash() {
	}

	public static String encode(BigDecimal latitude, BigDecimal longitude, int precision) {
		double lat = latitude.doubleValue();
		double lon = longitude.doubleValue();
		double[] latInterval = {-90.0, 90.0};
		double[] lonInterval = {-180.0, 180.0};
		StringBuilder hash = new StringBuilder();
		boolean isEven = true;
		int bit = 0;
		int ch = 0;

		while (hash.length() < precision) {
			if (isEven) {
				double mid = (lonInterval[0] + lonInterval[1]) / 2;
				if (lon >= mid) {
					ch |= 1 << (4 - bit);
					lonInterval[0] = mid;
				}
				else {
					lonInterval[1] = mid;
				}
			}
			else {
				double mid = (latInterval[0] + latInterval[1]) / 2;
				if (lat >= mid) {
					ch |= 1 << (4 - bit);
					latInterval[0] = mid;
				}
				else {
					latInterval[1] = mid;
				}
			}
			isEven = !isEven;
			if (bit < 4) {
				bit++;
			}
			else {
				hash.append(BASE32.charAt(ch));
				bit = 0;
				ch = 0;
			}
		}
		return hash.toString();
	}
}
