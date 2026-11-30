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

/**
 * Firmware ACQ samples are logarithmic electrometer millivolts
 * ({@code Y = vlog_uv / 1000}), not a linear voltage and not picoamps.
 * <p>
 * {@code V = mV / 1000}, {@code I(pA) = 100000 * 10^(V / 0.2)}.
 * {@code -800 mV} is {@code 10 pA} and {@code -600 mV} is {@code 100 pA}.
 * The detector status line uses this conversion while acquisition is running.
 * Non-finite input becomes 0.
 */
public final class FidSignalScale {

	/**
	 * One decade of current per 200 mV on this electrometer.
	 */
	private static final double VOLTS_PER_DECADE = 0.2d;
	/**
	 * Electrometer current at 0 V.
	 */
	private static final double PICOAMPS_AT_ZERO_VOLTS = 100_000d;

	private FidSignalScale() {

	}

	public static float picoamps(float millivolts) {

		if(!Float.isFinite(millivolts)) {
			return 0f;
		}
		double volts = millivolts / 1000.0d;
		double picoamps = PICOAMPS_AT_ZERO_VOLTS * Math.pow(10.0d, volts / VOLTS_PER_DECADE);
		if(!Double.isFinite(picoamps) || picoamps > Float.MAX_VALUE) {
			return 0f;
		}
		return (float)picoamps;
	}
}
