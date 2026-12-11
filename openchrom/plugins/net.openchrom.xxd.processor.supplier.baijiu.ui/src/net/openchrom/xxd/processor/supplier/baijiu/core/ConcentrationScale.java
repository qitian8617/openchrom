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
 * Method multiplier (dilution) and divisor (sample amount).
 * {@code result = value × multiplier / divisor}. Defaults are 1 and 1.
 */
public final class ConcentrationScale {

	private ConcentrationScale() {

	}

	public static double apply(double value, double multiplier, double divisor) {

		if(!Double.isFinite(value) || !Double.isFinite(multiplier) || !Double.isFinite(divisor) || divisor == 0.0d) {
			return Double.NaN;
		}
		return value * multiplier / divisor;
	}

	public static boolean usable(double multiplier, double divisor) {

		return Double.isFinite(multiplier) && Double.isFinite(divisor) && divisor != 0.0d;
	}
}
