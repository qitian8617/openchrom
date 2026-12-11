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
 * and does not contract while the run is drawing. The lowest sample stays a
 * visible fraction of the axis above the bottom border, and 0 stays inside
 * the window when the signal is negative.
 */
public final class AcquisitionDisplayRange {

	public static final int MIN_WINDOW_MS = 60_000;
	/** Step used once the elapsed time passes {@link #MIN_WINDOW_MS}. */
	public static final int GROW_STEP_MS = 5_000;
	/** Empty chart before the first points. Not the live window of a running acquisition. */
	public static final int DEFAULT_RUN_MS = 30 * 60_000;
	/** First live window, in displayed pA. Same number as {@link ChromatogramSignalDisplay#INITIAL_PA}. */
	public static final float EMPTY_Y_MAX = ChromatogramSignalDisplay.INITIAL_PA;
	/**
	 * Fraction of the Y axis kept below the lowest sample. Eight percent of a
	 * two-picoampere baseline is invisible on a window that reaches 0.
	 */
	static final float BASELINE_CLEARANCE = 0.12f;
	static final float Y_HEADROOM = 0.25f;

	private AcquisitionDisplayRange() {
	}

	public record Axis(int xStart, int xStop, float yMin, float yMax) {
	}

	/**
	 * What the chart should show. {@code policy} is the fixed window.
	 * {@code zoom} is an operator range, or null when the fixed window is showing.
	 * {@code shown} is the one to paint.
	 */
	public record Choice(Axis shown, Axis policy, Axis zoom) {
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

	public static boolean operatorAdjustedY(double yMin, double yMax, Axis applied) {

		if(applied == null || !Double.isFinite(yMin) || !Double.isFinite(yMax) || yMax <= yMin) {
			return false;
		}
		double span = Math.max(1e-3d, applied.yMax() - applied.yMin());
		return Math.abs(yMin - applied.yMin()) > span * 0.08d || Math.abs(yMax - applied.yMax()) > span * 0.08d;
	}

	/**
	 * True when the chart is still on {@code applied}. A few pixels of chart
	 * padding is the same window.
	 */
	public static boolean sameWindow(double xMin, double xMax, double yMin, double yMax, Axis applied) {

		return applied != null && !operatorAdjustedX(xMin, xMax, applied) && !operatorAdjustedY(yMin, yMax, applied);
	}

	/**
	 * Pick the range to paint. A fit to the series is put back on the fixed
	 * window, or on the operator zoom if there is one. A range that matches
	 * neither is a new zoom. Passing NaN for the chart range means the chart
	 * has no range yet.
	 */
	public static Choice choose(Axis policy, Axis previousPolicy, Axis zoom, double xMin, double xMax, double yMin, double yMax, int dataStop, boolean minutesOnPrimary) {

		if(policy == null) {
			return null;
		}
		boolean finite = Double.isFinite(xMin) && Double.isFinite(xMax) && Double.isFinite(yMin) && Double.isFinite(yMax) && xMax > xMin && yMax > yMin;
		boolean snapped = finite && isSeriesExtent(xMin, xMax, dataStop);
		boolean onPolicy = finite && (sameWindow(xMin, xMax, yMin, yMax, policy) || sameWindow(xMin, xMax, yMin, yMax, previousPolicy));
		boolean onZoom = finite && zoom != null && sameWindow(xMin, xMax, yMin, yMax, zoom);
		/*
		 * ChemClipse's Y fit forces the top to 0 when the signal is negative.
		 * That is the scale flash, not an operator zoom.
		 */
		boolean forcedZero = finite && yMax <= 1d && yMax >= -1d && policy.yMax() > 1f;
		Axis nextZoom = zoom;
		if(finite && !snapped && !onPolicy && !onZoom && !minutesOnPrimary && !forcedZero) {
			nextZoom = new Axis((int)Math.round(xMin), (int)Math.round(xMax), (float)yMin, (float)yMax);
		} else if(finite && onPolicy && !snapped && !minutesOnPrimary) {
			nextZoom = null;
		}
		return new Choice(nextZoom != null ? nextZoom : policy, policy, nextZoom);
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
		float yMin;
		float yMax;
		if(previous == null) {
			yMin = Math.min(0f, fitted.min());
			yMax = Math.max(EMPTY_Y_MAX, Math.max(fitted.max(), yMin + floor));
			if(fitted.max() > EMPTY_Y_MAX) {
				float span = Math.max(floor, yMax - yMin);
				yMax = yMin + span * (1f + Y_HEADROOM);
			}
		} else {
			yMin = previous.yMin();
			yMax = previous.yMax();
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
		}
		return withBaselineClearance(low, high, yMin, yMax);
	}

	/**
	 * Put a visible gap under the lowest sample. The gap is a fraction of the
	 * whole axis, so a flat baseline near −2300 pA is not drawn on the border
	 * of a window whose top is 0. A negative signal also keeps 0 on screen.
	 */
	static float[] withBaselineClearance(float dataMin, float dataMax, float yMin, float yMax) {

		if(!Float.isFinite(dataMin) || !Float.isFinite(dataMax) || !(yMax > yMin)) {
			return new float[]{yMin, yMax};
		}
		float sample = Math.min(dataMin, dataMax);
		if(sample < 0f && yMax <= 0f) {
			yMax = Math.max(yMax, EMPTY_Y_MAX);
		}
		float limit = (sample - BASELINE_CLEARANCE * yMax) / (1f - BASELINE_CLEARANCE);
		if(yMin > limit) {
			yMin = limit;
		}
		if(!(yMax > yMin)) {
			yMax = yMin + Math.max(1f, Math.abs(sample));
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
