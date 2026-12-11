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

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * How often the live chart may rebuild on the UI thread, and a display-only
 * downsample. Stored acquisition points are not dropped or filtered.
 */
public final class AcquisitionDisplayCadence {

	public static final int MAX_DISPLAY_POINTS = 2_400;

	private AcquisitionDisplayCadence() {
	}

	public static int intervalMs(int scans) {

		if(scans >= 20_000) {
			return 600;
		}
		if(scans >= 5_000) {
			return 300;
		}
		return 150;
	}

	public static boolean due(long lastNanos, long nowNanos, int scans) {

		if(lastNanos <= 0L || nowNanos <= lastNanos) {
			return true;
		}
		return nowNanos - lastNanos >= intervalMs(scans) * 1_000_000L;
	}

	/**
	 * Min/max buckets so a peak in a bucket is still drawn. Returns
	 * {@code null} when the series is already small enough. The first and
	 * last input points are kept.
	 */
	public static double[][] decimate(double[] x, double[] y, int maxPoints) {

		if(x == null || y == null || x.length != y.length || x.length <= maxPoints || maxPoints < 4) {
			return null;
		}
		int buckets = maxPoints / 2;
		double[] outX = new double[buckets * 2];
		double[] outY = new double[buckets * 2];
		int n = x.length;
		int w = 0;
		for(int b = 0; b < buckets; b++) {
			int from = (int)((long)b * n / buckets);
			int to = b == buckets - 1 ? n : (int)((long)(b + 1) * n / buckets);
			if(to <= from) {
				to = Math.min(n, from + 1);
			}
			int minI = from;
			int maxI = from;
			for(int i = from + 1; i < to; i++) {
				if(y[i] < y[minI]) {
					minI = i;
				}
				if(y[i] > y[maxI]) {
					maxI = i;
				}
			}
			int first = Math.min(minI, maxI);
			int second = Math.max(minI, maxI);
			if(second == first) {
				second = to - 1;
			}
			outX[w] = x[first];
			outY[w] = y[first];
			w++;
			outX[w] = x[second];
			outY[w] = y[second];
			w++;
		}
		outX[0] = x[0];
		outY[0] = y[0];
		outX[w - 1] = x[n - 1];
		outY[w - 1] = y[n - 1];
		return new double[][]{outX, outY};
	}

	/**
	 * One queued UI runnable. Later callers share that runnable instead of
	 * stacking more work on the display thread.
	 */
	public static final class Gate {

		private final AtomicBoolean queued = new AtomicBoolean();

		public boolean tryAcquire() {

			return queued.compareAndSet(false, true);
		}

		public void release() {

			queued.set(false);
		}
	}
}
