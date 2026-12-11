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
 * Live chart axis. Stored scans are not changed.
 * <p>
 * X stays on the planned run when one is known, so the first seconds do not
 * fill the window and later points do not shrink the trace. Without a plan
 * the window follows the elapsed time: one minute until the run passes it,
 * then it grows with the points. A 30 minute placeholder parks a one-minute
 * run on the left edge, so that is not the live window. Y is signed
 * picoamperes. It starts at 0–50 and expands, including a negative baseline,
 * and does not contract while the run is drawing.
 */
public final class AcquisitionDisplayRange {

	public static final int MIN_WINDOW_MS = 60_000;
	/** Step used once the elapsed time passes {@link #MIN_WINDOW_MS}. */
	public static final int GROW_STEP_MS = 5_000;
	/** Empty chart before the first points. Not the live window of a running acquisition. */
	public static final int DEFAULT_RUN_MS = 30 * 60_000;
	/** First live window, in displayed pA. Same number as {@link ChromatogramSignalDisplay#INITIAL_PA}. */
	public static final float EMPTY_Y_MAX = ChromatogramSignalDisplay.INITIAL_PA;
	static final float Y_HEADROOM = 0.25f;

	private AcquisitionDisplayRange() {
	}

	public record Axis(int xStart, int xStop, float yMin, float yMax) {
	}

	public static Axis live(int dataStart, int dataStop, float dataMin, float dataMax, int plannedStopMs, Axis previous) {

		int xStart = Math.min(0, dataStart);
		int xStop = stableXStop(Math.max(dataStart, dataStop), plannedStopMs, previous);
		if(xStop <= xStart) {
			xStop = xStart + MIN_WINDOW_MS;
		}
		float[] y = stableY(dataMin, dataMax, previous);
		return new Axis(xStart, xStop, y[0], y[1]);
	}

	/**
	 * True when the visible X range is the series itself: it starts at the
	 * origin and ends on the last stored point. That is the chart fitting
	 * the scans, not an operator zoom. Adopting it makes the newest point
	 * stick to the right edge and the window grow with every sample.
	 */
	public static boolean isSeriesExtent(double xMin, double xMax, int dataStop) {

		if(!Double.isFinite(xMin) || !Double.isFinite(xMax) || xMax <= xMin || dataStop <= 0) {
			return false;
		}
		double stop = dataStop;
		double tolerance = Math.max(500d, stop * 0.12d);
		boolean startsAtOrigin = xMin <= tolerance;
		boolean endsAtData = Math.abs(xMax - stop) <= tolerance;
		return startsAtOrigin && endsAtData;
	}

	/**
	 * True when the chart X range is no longer the axis this policy applied.
	 * A small chart padding is not treated as an operator zoom.
	 */
	public static boolean operatorAdjustedX(double xMin, double xMax, Axis applied) {

		if(applied == null || !Double.isFinite(xMin) || !Double.isFinite(xMax) || xMax <= xMin) {
			return false;
		}
		double span = Math.max(1d, applied.xStop() - applied.xStart());
		return Math.abs(xMin - applied.xStart()) > span * 0.08d || Math.abs(xMax - applied.xStop()) > span * 0.08d;
	}

	static int stableXStop(int dataStop, int plannedStopMs, Axis previous) {

		int data = Math.max(0, dataStop);
		if(previous != null && plannedStopMs <= 0 && data > 0 && previous.xStop() > Math.max(MIN_WINDOW_MS, data) * 3) {
			previous = null;
		}
		if(plannedStopMs > 0) {
			int stop = Math.max(plannedStopMs, data);
			return previous == null ? stop : Math.max(stop, previous.xStop());
		}
		int followed = roundUp(Math.max(MIN_WINDOW_MS, (int)Math.ceil(data * 1.08d)), GROW_STEP_MS);
		if(previous == null) {
			return followed;
		}
		return Math.max(previous.xStop(), followed);
	}

	static float[] stableY(float dataMin, float dataMax, Axis previous) {

		float low = Float.isFinite(dataMin) ? dataMin : 0f;
		float high = Float.isFinite(dataMax) ? dataMax : low;
		if(high < low) {
			float swap = low;
			low = high;
			high = swap;
		}
		AcquisitionTraceGeometry.SignalAxis fitted = AcquisitionTraceGeometry.signalAxis(low, high);
		float floor = Math.max(1.0e-3f, Math.abs(high) * 0.5f);
		if(previous == null) {
			float yMin = Math.min(0f, fitted.min());
			float yMax = Math.max(EMPTY_Y_MAX, Math.max(fitted.max(), yMin + floor));
			if(fitted.max() > EMPTY_Y_MAX) {
				float span = Math.max(floor, yMax - yMin);
				yMax = yMin + span * (1f + Y_HEADROOM);
			}
			return new float[]{yMin, yMax};
		}
		float yMin = previous.yMin();
		float yMax = previous.yMax();
		if(fitted.min() < yMin) {
			yMin = fitted.min();
		}
		if(fitted.max() > yMax) {
			float span = Math.max(yMax - yMin, fitted.max() - yMin);
			yMax = fitted.max() + span * Y_HEADROOM;
		}
		if(!(yMax > yMin)) {
			yMax = yMin + floor;
		}
		return new float[]{yMin, yMax};
	}

	private static int roundUp(int value, int step) {

		if(step <= 1) {
			return value;
		}
		int mod = value % step;
		if(mod == 0) {
			return value;
		}
		return value + (step - mod);
	}
}
