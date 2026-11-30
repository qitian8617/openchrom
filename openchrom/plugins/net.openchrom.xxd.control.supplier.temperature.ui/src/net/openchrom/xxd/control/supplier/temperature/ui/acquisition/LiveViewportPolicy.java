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
 * Decides whether a live chromatogram is still showing the whole run.
 * <p>
 * ChemClipse can open the next run on a leftover axis: Y through 0, or a tight
 * positive picoamp window from the previous autoscale. Neither matches
 * {@link AcquisitionTraceGeometry#signalAxis(float, float)}. Treating either as
 * a user zoom slides X and freezes Y, so a drifting baseline leaves the plot.
 * A real zoom is an X window whose Y still contains that data axis.
 */
public final class LiveViewportPolicy {

	private LiveViewportPolicy() {
	}

	public record Window(double xMin, double xMax, double yMin, double yMax) {
	}

	/**
	 * @return {@code null} when the editor should show the whole run so far,
	 *         with Y taken from the data-following axis. Otherwise the user's
	 *         X window, slid so its right edge stays on the latest retention
	 *         time, and the user's Y range. Y is kept only when it still
	 *         contains {@code [axisMin, axisMax]}.
	 */
	public static Window follow(Window actual, int startRetentionTime, int stopRetentionTime, float axisMin, float axisMax) {

		if(!usable(actual)) {
			return null;
		}
		if(zeroAnchored(actual, axisMin, axisMax) || coversRun(actual, startRetentionTime, stopRetentionTime) || !coversDataAxis(actual, axisMin, axisMax)) {
			return null;
		}
		double window = actual.xMax() - actual.xMin();
		double right = stopRetentionTime;
		double left = Math.max(startRetentionTime, right - window);
		return new Window(left, right, actual.yMin(), actual.yMax());
	}

	/**
	 * True when the visible Y range contains the data-following axis. A tiny
	 * slack absorbs float noise; a window that clips the baseline does not.
	 */
	static boolean coversDataAxis(Window actual, float axisMin, float axisMax) {

		double scale = Math.max(Math.abs(axisMin), Math.abs(axisMax));
		double slack = Math.max(1.0e-12d, scale * 1.0e-6d);
		return actual.yMin() <= axisMin + slack && actual.yMax() >= axisMax - slack;
	}

	static boolean zeroAnchored(Window actual, float axisMin, float axisMax) {

		boolean axisIncludesZero = axisMin <= 0f && axisMax >= 0f;
		boolean actualIncludesZero = actual.yMin() <= 0d && actual.yMax() >= 0d;
		return actualIncludesZero && !axisIncludesZero;
	}

	private static boolean coversRun(Window actual, int startRetentionTime, int stopRetentionTime) {

		double fullSpan = (double)stopRetentionTime - startRetentionTime;
		if(!(fullSpan > 0d)) {
			return true;
		}
		double slack = Math.max(1d, fullSpan * 0.01d);
		return actual.xMin() <= startRetentionTime + slack && actual.xMax() >= stopRetentionTime - slack;
	}

	private static boolean usable(Window actual) {

		return actual != null && Double.isFinite(actual.xMin()) && Double.isFinite(actual.xMax()) && Double.isFinite(actual.yMin()) && Double.isFinite(actual.yMax()) && actual.xMax() > actual.xMin() && actual.yMax() > actual.yMin();
	}
}
