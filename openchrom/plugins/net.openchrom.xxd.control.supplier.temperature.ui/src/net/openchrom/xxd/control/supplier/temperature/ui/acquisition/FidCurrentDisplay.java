/*******************************************************************************
 * Copyright (c) 2026 OpenChrom.
 *
 * This program and the accompanying materials are made
 * available under the terms of the Eclipse Public License 2.0
 * which is available at https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package net.openchrom.xxd.control.supplier.temperature.ui.acquisition;

import net.openchrom.xxd.control.supplier.temperature.ui.communication.FidReadiness;
import net.openchrom.xxd.control.supplier.temperature.ui.communication.GcTcpConnection;

/**
 * Picoamps shown on the detector status line. While acquisition is running and a
 * live ACQ sample has arrived, the F407 {@code currentPa} cache is stale, so the
 * number comes from {@link FidSignalScale#picoamps(float)}. Otherwise the cached
 * {@code READ_FID_STATUS} integer is used. This does not read the instrument.
 */
public final class FidCurrentDisplay {

	private FidCurrentDisplay() {

	}

	public static String text(boolean acquiring, Float latestMillivolts, GcTcpConnection.FidStatus status) {

		if(acquiring && latestMillivolts != null && Float.isFinite(latestMillivolts.floatValue())) {
			return formatSample(latestMillivolts.floatValue());
		}
		return FidReadiness.formatPa(status);
	}

	public static String formatSample(float millivolts) {

		return formatLive(FidSignalScale.picoamps(millivolts));
	}

	public static String formatLive(float picoamps) {

		if(!Float.isFinite(picoamps)) {
			return "0";
		}
		long rounded = Math.round(picoamps);
		if(rounded < 0L) {
			return "0";
		}
		if(rounded > Integer.MAX_VALUE) {
			return Integer.toString(Integer.MAX_VALUE);
		}
		return Long.toString(rounded);
	}

	/**
	 * Replaces only the current token in an existing status line. The flame,
	 * valve, and temperature text stays put, and a missing token is left unchanged
	 * so the caller can decide whether a full line is needed.
	 */
	public static String replaceCurrent(String statusText, String picoampText, boolean chinese) {

		if(statusText == null || picoampText == null) {
			return statusText;
		}
		String marker = chinese ? " · 电流 " : " · I ";
		int start = statusText.indexOf(marker);
		if(start < 0) {
			return statusText;
		}
		int valueStart = start + marker.length();
		int unit = statusText.indexOf(" pA", valueStart);
		if(unit < 0) {
			return statusText;
		}
		return statusText.substring(0, valueStart) + picoampText + statusText.substring(unit);
	}
}
