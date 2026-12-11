/*******************************************************************************
 * Copyright (c) 2026 OpenChrom.
 *
 * This program and the accompanying materials are made
 * available under the terms of the Eclipse Public License 2.0
 * which is available at https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package net.openchrom.xxd.processor.supplier.baijiu.core;

/**
 * Percent concentration.
 * <p>
 * Normalization: {@code percent = response / Σ response × 100}, then
 * {@link ConcentrationScale}. No response factor.
 * <p>
 * Corrected normalization: {@code percent = (response × RF) / Σ(response × RF) × 100},
 * then the same scale. Every included component needs a finite RF greater than 0,
 * or the whole run is refused.
 */
public final class NormalizationMath {

	private NormalizationMath() {

	}

	public static final class Outcome {

		public final boolean ok;
		public final String reason;
		public final double[] percent;

		private Outcome(boolean ok, String reason, double[] percent) {

			this.ok = ok;
			this.reason = reason == null ? "" : reason;
			this.percent = percent == null ? new double[0] : percent;
		}
	}

	public static Outcome normalization(double[] response, double multiplier, double divisor) {

		if(response == null || response.length == 0) {
			return fail("\u6ca1\u6709\u53ef\u5f52\u4e00\u7684\u5cf0\u3002");
		}
		if(!ConcentrationScale.usable(multiplier, divisor)) {
			return fail("\u4e58\u6570\u6216\u9664\u6570\u65e0\u6548\u3002");
		}
		double[] used = new double[response.length];
		double sum = 0.0d;
		for(int i = 0; i < response.length; i++) {
			double value = response[i];
			if(!Double.isFinite(value) || value < 0.0d) {
				value = 0.0d;
			}
			used[i] = value;
			sum += value;
		}
		if(!(sum > 0.0d)) {
			return fail("\u54cd\u5e94\u603b\u548c\u4e3a 0\uff0c\u65e0\u6cd5\u5f52\u4e00\u3002");
		}
		double[] percent = new double[used.length];
		for(int i = 0; i < used.length; i++) {
			percent[i] = ConcentrationScale.apply(used[i] / sum * 100.0d, multiplier, divisor);
		}
		return new Outcome(true, "", percent);
	}

	public static Outcome correctedNormalization(double[] response, double[] responseFactor, double multiplier, double divisor) {

		if(response == null || responseFactor == null || response.length == 0 || response.length != responseFactor.length) {
			return fail("\u6821\u6b63\u5f52\u4e00\u7f3a\u5c11\u7ec4\u5206\u6216\u6821\u6b63\u56e0\u5b50\u3002");
		}
		if(!ConcentrationScale.usable(multiplier, divisor)) {
			return fail("\u4e58\u6570\u6216\u9664\u6570\u65e0\u6548\u3002");
		}
		double[] weighted = new double[response.length];
		double sum = 0.0d;
		for(int i = 0; i < response.length; i++) {
			double rf = responseFactor[i];
			if(!Double.isFinite(rf) || rf <= 0.0d) {
				return fail("\u6709\u7ec4\u5206\u6ca1\u6709\u6709\u6548\u6821\u6b63\u56e0\u5b50\uff0c\u5df2\u505c\u6b62\u6821\u6b63\u5f52\u4e00\u3002");
			}
			double value = response[i];
			if(!Double.isFinite(value) || value < 0.0d) {
				value = 0.0d;
			}
			weighted[i] = value * rf;
			sum += weighted[i];
		}
		if(!(sum > 0.0d)) {
			return fail("\u6821\u6b63\u54cd\u5e94\u603b\u548c\u4e3a 0\uff0c\u65e0\u6cd5\u6821\u6b63\u5f52\u4e00\u3002");
		}
		double[] percent = new double[weighted.length];
		for(int i = 0; i < weighted.length; i++) {
			percent[i] = ConcentrationScale.apply(weighted[i] / sum * 100.0d, multiplier, divisor);
		}
		return new Outcome(true, "", percent);
	}

	private static Outcome fail(String reason) {

		return new Outcome(false, reason, new double[0]);
	}
}
