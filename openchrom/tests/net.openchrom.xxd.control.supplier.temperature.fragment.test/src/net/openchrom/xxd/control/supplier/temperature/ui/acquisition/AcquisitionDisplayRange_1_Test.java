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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

public class AcquisitionDisplayRange_1_Test {

	@Test
	public void plannedRunKeepsXStableWhilePointsArrive() {

		int planned = 19 * 60_000;
		AcquisitionDisplayRange.Axis first = AcquisitionDisplayRange.live(0, 2_000, 0.10f, 0.12f, planned, null);
		AcquisitionDisplayRange.Axis later = AcquisitionDisplayRange.live(0, 40_000, 0.10f, 0.40f, planned, first);
		assertEquals(0, first.xStart());
		assertEquals(planned, first.xStop());
		assertEquals(planned, later.xStop());
		assertTrue(later.yMax() >= first.yMax());
	}

	@Test
	public void xExtendsWhenTheRunPassesThePlanAndDoesNotShrink() {

		int planned = 60_000;
		AcquisitionDisplayRange.Axis plannedAxis = AcquisitionDisplayRange.live(0, 10_000, 0f, 1f, planned, null);
		AcquisitionDisplayRange.Axis overrun = AcquisitionDisplayRange.live(0, 90_000, 0f, 1f, planned, plannedAxis);
		AcquisitionDisplayRange.Axis still = AcquisitionDisplayRange.live(0, 50_000, 0f, 1f, planned, overrun);
		assertEquals(90_000, overrun.xStop());
		assertEquals(90_000, still.xStop());
	}

	@Test
	public void withoutAPlanTheWindowFollowsElapsedTime() {

		AcquisitionDisplayRange.Axis first = AcquisitionDisplayRange.live(0, 2_000, 1f, 1f, 0, null);
		AcquisitionDisplayRange.Axis inside = AcquisitionDisplayRange.live(0, 30_000, 1f, 1.2f, 0, first);
		AcquisitionDisplayRange.Axis grown = AcquisitionDisplayRange.live(0, 70_000, 1f, 2f, 0, inside);
		assertEquals(AcquisitionDisplayRange.MIN_WINDOW_MS, first.xStop());
		assertEquals(AcquisitionDisplayRange.MIN_WINDOW_MS, inside.xStop());
		assertTrue(grown.xStop() >= 70_000);
		assertTrue(grown.xStop() < 30 * 60_000);
		assertTrue(grown.xStop() >= inside.xStop());
	}

	@Test
	public void negativeBaselineStaysOnTheAxis() {

		AcquisitionDisplayRange.Axis axis = AcquisitionDisplayRange.live(0, 52_000, -2303f, -2200f, 0, null);
		assertTrue(axis.yMin() < -2303f);
		assertTrue(axis.yMax() > 0f, "zero stays on a negative baseline");
		assertTrue(baselineGap(-2303f, axis) >= 0.10d, "baseline gap " + baselineGap(-2303f, axis));
		assertTrue(axis.xStop() >= 52_000);
		assertTrue(axis.xStop() < 30 * 60_000);
	}

	/**
	 * 520 points at 100 ms is 51.9 s (0.865 min). The acquiring screenshot
	 * showed that run as a short stub on a ~0.7 min axis. The last point has
	 * to sit on the elapsed time, inside an axis that is still about a minute.
	 */
	@Test
	public void fiftyTwoSecondRunEndsAtTheElapsedTime() {

		int elapsedMs = 51_900;
		AcquisitionDisplayRange.Axis axis = AcquisitionDisplayRange.live(0, elapsedMs, -2303f, -2200f, 0, null);
		assertTrue(axis.xStop() >= elapsedMs);
		assertTrue(axis.xStop() <= 90_000, "axis must not stay on a multi-minute placeholder, was " + axis.xStop());
		double fraction = elapsedMs / (double)axis.xStop();
		assertTrue(fraction > 0.8d, "last point fraction " + fraction);
	}

	@Test
	public void yDoesNotContractWhenTheSignalReturnsTowardBaseline() {

		AcquisitionDisplayRange.Axis peak = AcquisitionDisplayRange.live(0, 1_000, 0f, 10f, 60_000, null);
		AcquisitionDisplayRange.Axis back = AcquisitionDisplayRange.live(0, 2_000, 0f, 1f, 60_000, peak);
		assertTrue(back.yMax() >= peak.yMax() - 0.01f);
		assertTrue(back.yMin() <= peak.yMin() + 0.01f);
		assertTrue(peak.yMax() > 10f);
	}

	@Test
	public void savedRunShorterThanOneMinuteKeepsTheMinuteWindow() {

		int elapsedMs = 13_500;
		AcquisitionDisplayRange.Axis axis = AcquisitionDisplayRange.live(0, elapsedMs, -2318f, -2316f, 0, null);
		assertEquals(AcquisitionDisplayRange.MIN_WINDOW_MS, axis.xStop());
		assertTrue(axis.yMin() < -2318f);
		assertTrue(axis.yMax() > 0f);
		assertTrue(baselineGap(-2318f, axis) >= 0.10d, "baseline gap " + baselineGap(-2318f, axis));
		assertFalse(AcquisitionDisplayRange.isSeriesExtent(0d, axis.xStop(), elapsedMs));
		AcquisitionDisplayRange.Axis stopped = AcquisitionDisplayRange.live(0, elapsedMs, -2318f, -2316f, 0, axis);
		assertEquals(axis.xStop(), stopped.xStop());
		assertEquals(axis.yMin(), stopped.yMin(), 0.01f);
		assertEquals(axis.yMax(), stopped.yMax(), 0.01f);
	}

	@Test
	public void stoppedMethodRunKeepsTheMethodWindowAndTheSameY() {

		int planned = 19 * 60_000;
		AcquisitionDisplayRange.Axis live = AcquisitionDisplayRange.live(0, 13_500, -2318f, -2316f, planned, null);
		AcquisitionDisplayRange.Axis stopped = AcquisitionDisplayRange.live(0, 13_500, -2318f, -2316f, planned, live);
		assertEquals(planned, live.xStop());
		assertEquals(planned, stopped.xStop());
		assertEquals(live.yMin(), stopped.yMin(), 0.01f);
		assertEquals(live.yMax(), stopped.yMax(), 0.01f);
		assertTrue(stopped.yMax() > 0f);
		assertTrue(baselineGap(-2318f, stopped) >= 0.10d);
	}

	@Test
	public void thirtyMinutePlaceholderIsNotTheLiveWindow() {

		AcquisitionDisplayRange.Axis placeholder = new AcquisitionDisplayRange.Axis(0, AcquisitionDisplayRange.DEFAULT_RUN_MS, -2600f, 50f);
		AcquisitionDisplayRange.Axis live = AcquisitionDisplayRange.live(0, 13_500, -2318f, -2316f, 0, placeholder);
		assertEquals(AcquisitionDisplayRange.MIN_WINDOW_MS, live.xStop());
	}

	@Test
	public void seriesFitReturnsToTheWindowAndAZoomIsKept() {

		AcquisitionDisplayRange.Axis policy = AcquisitionDisplayRange.live(0, 13_500, -2318f, -2316f, 0, null);
		AcquisitionDisplayRange.Choice fitted = AcquisitionDisplayRange.choose(policy, null, null, 0d, 13_500d, policy.yMin(), policy.yMax(), 13_500, false);
		assertEquals(policy.xStop(), fitted.shown().xStop());
		assertNull(fitted.zoom());
		AcquisitionDisplayRange.Choice zoomed = AcquisitionDisplayRange.choose(policy, policy, null, 2_000d, 8_000d, -100f, 20f, 13_500, false);
		assertNotNull(zoomed.zoom());
		assertEquals(8_000, zoomed.shown().xStop());
		AcquisitionDisplayRange.Choice still = AcquisitionDisplayRange.choose(policy, policy, zoomed.zoom(), 2_000d, 8_000d, -100f, 20f, 13_500, false);
		assertEquals(8_000, still.shown().xStop());
		AcquisitionDisplayRange.Choice snapped = AcquisitionDisplayRange.choose(policy, policy, zoomed.zoom(), 0d, 13_500d, -2318f, -2316f, 13_500, false);
		assertEquals(8_000, snapped.shown().xStop(), "a fit to the series must not drop the operator zoom");
		AcquisitionDisplayRange.Choice back = AcquisitionDisplayRange.choose(policy, policy, zoomed.zoom(), 0d, policy.xStop(), policy.yMin(), policy.yMax(), 13_500, false);
		assertNull(back.zoom());
		assertEquals(policy.xStop(), back.shown().xStop());
	}

	@Test
	public void growingTheWindowIsNotTreatedAsAZoom() {

		AcquisitionDisplayRange.Axis first = AcquisitionDisplayRange.live(0, 30_000, 1f, 1f, 0, null);
		AcquisitionDisplayRange.Axis grown = AcquisitionDisplayRange.live(0, 70_000, 1f, 2f, 0, first);
		assertTrue(grown.xStop() > first.xStop());
		AcquisitionDisplayRange.Choice choice = AcquisitionDisplayRange.choose(grown, first, null, 0d, first.xStop(), first.yMin(), first.yMax(), 70_000, false);
		assertNull(choice.zoom());
		assertEquals(grown.xStop(), choice.shown().xStop());
	}

	@Test
	public void forcedZeroScaleIsNotAnOperatorZoom() {

		AcquisitionDisplayRange.Axis policy = AcquisitionDisplayRange.live(0, 13_500, -2318f, -2316f, 0, null);
		AcquisitionDisplayRange.Choice flashed = AcquisitionDisplayRange.choose(policy, policy, null, 0d, policy.xStop(), -2318d, 0d, 13_500, false);
		assertNull(flashed.zoom());
		assertEquals(policy.yMin(), flashed.shown().yMin(), 0.01f);
		assertEquals(policy.yMax(), flashed.shown().yMax(), 0.01f);
	}

	@Test
	public void fittingTheSeriesIsNotAnOperatorZoom() {

		int elapsedMs = 2_280;
		assertTrue(AcquisitionDisplayRange.isSeriesExtent(0d, elapsedMs, elapsedMs));
		assertTrue(AcquisitionDisplayRange.isSeriesExtent(0d, 0.038d * 60_000d, elapsedMs));
		AcquisitionDisplayRange.Axis window = AcquisitionDisplayRange.live(0, elapsedMs, -2300f, -2200f, 0, null);
		assertEquals(AcquisitionDisplayRange.MIN_WINDOW_MS, window.xStop());
		assertFalse(AcquisitionDisplayRange.isSeriesExtent(0d, window.xStop(), elapsedMs));
		assertTrue(AcquisitionDisplayRange.operatorAdjustedX(0d, elapsedMs, window));
	}

	@Test
	public void operatorZoomIsDistinctFromTheAppliedAxis() {

		AcquisitionDisplayRange.Axis applied = new AcquisitionDisplayRange.Axis(0, 1_140_000, 0f, 12f);
		assertFalse(AcquisitionDisplayRange.operatorAdjustedX(0, 1_140_000, applied));
		assertFalse(AcquisitionDisplayRange.operatorAdjustedX(-100, 1_150_000, applied));
		assertTrue(AcquisitionDisplayRange.operatorAdjustedX(200_000, 400_000, applied));
	}

	@Test
	public void decimateKeepsEndsAndCapsLength() {

		int n = 10_000;
		double[] x = new double[n];
		double[] y = new double[n];
		for(int i = 0; i < n; i++) {
			x[i] = i;
			y[i] = i == 5000 ? 100d : 1d;
		}
		assertNull(AcquisitionDisplayCadence.decimate(x, y, n));
		double[][] reduced = AcquisitionDisplayCadence.decimate(x, y, AcquisitionDisplayCadence.MAX_DISPLAY_POINTS);
		assertNotNull(reduced);
		assertTrue(reduced[0].length <= AcquisitionDisplayCadence.MAX_DISPLAY_POINTS);
		assertEquals(0d, reduced[0][0]);
		assertEquals(n - 1d, reduced[0][reduced[0].length - 1]);
		double max = reduced[1][0];
		for(double value : reduced[1]) {
			max = Math.max(max, value);
		}
		assertEquals(100d, max);
	}

	@Test
	public void cadenceSlowsAsScansGrowAndCoalesces() {

		assertEquals(150, AcquisitionDisplayCadence.intervalMs(100));
		assertEquals(300, AcquisitionDisplayCadence.intervalMs(5_000));
		assertEquals(600, AcquisitionDisplayCadence.intervalMs(20_000));
		assertTrue(AcquisitionDisplayCadence.due(0L, 1L, 100));
		assertFalse(AcquisitionDisplayCadence.due(1_000_000_000L, 1_000_000_000L + 50_000_000L, 100));
		assertTrue(AcquisitionDisplayCadence.due(1_000_000_000L, 1_000_000_000L + 200_000_000L, 100));
		AcquisitionDisplayCadence.Gate gate = new AcquisitionDisplayCadence.Gate();
		assertTrue(gate.tryAcquire());
		assertFalse(gate.tryAcquire());
		gate.release();
		assertTrue(gate.tryAcquire());
	}

	@Test
	public void planCapturesLookupForTheRun() {

		AcquisitionDisplayPlan.clearRun();
		AcquisitionDisplayPlan.setLookup(() -> 19 * 60_000);
		AcquisitionDisplayPlan.captureForRun();
		assertEquals(19 * 60_000, AcquisitionDisplayPlan.activeStopMs());
		Object run = new Object();
		assertEquals(19 * 60_000, AcquisitionDisplayPlan.stopMsFor(run));
		assertEquals(0, AcquisitionDisplayPlan.stopMsFor(new Object()));
		AcquisitionDisplayPlan.setLookup(() -> 5_000);
		assertEquals(19 * 60_000, AcquisitionDisplayPlan.activeStopMs());
		AcquisitionDisplayPlan.clearRun();
		assertEquals(0, AcquisitionDisplayPlan.activeStopMs());
		assertEquals(19 * 60_000, AcquisitionDisplayPlan.stopMsFor(run));
		assertEquals(0, AcquisitionDisplayPlan.stopMsFor(new Object()));
		AcquisitionDisplayPlan.setLookup(null);
	}

	private static double baselineGap(float sample, AcquisitionDisplayRange.Axis axis) {

		return (sample - axis.yMin()) / (double)(axis.yMax() - axis.yMin());
	}

	@Test
	public void liveWindowAndStatusUsePicoamperesWithoutRewritingTheStoredSample() {

		assertEquals(1f, ChromatogramSignalDisplay.STORED_TO_PA);
		assertEquals(0.12f, ChromatogramSignalDisplay.toPicoampere(0.12f), 0.0001f);
		assertEquals(50f, ChromatogramSignalDisplay.INITIAL_PA);
		assertEquals(ChromatogramSignalDisplay.INITIAL_PA, AcquisitionDisplayRange.EMPTY_Y_MAX);
		assertTrue(ChromatogramSignalDisplay.AXIS_TITLE.contains("pA"));
		assertFalse(ChromatogramSignalDisplay.AXIS_TITLE.contains("mV"));
		AcquisitionDisplayRange.Axis first = AcquisitionDisplayRange.live(0, 1_000, 0f, 0.2f, 19 * 60_000, null);
		assertEquals(50f, first.yMax(), 0.01f);
	}
}
