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
 * Single-point external standard.
 * <p>
 * {@code RF = C_std / A_std}, {@code C = RF × A_sample}. Amount is
 * proportional to peak area. This is not the internal-standard ratio.
 */
public final class ExternalStandardMath {

	private ExternalStandardMath() {

	}

	public static double responseFactor(double standardGramsPerLiter, double standardArea) {

		if(!Double.isFinite(standardGramsPerLiter) || !Double.isFinite(standardArea) || standardGramsPerLiter <= 0.0d || standardArea <= 0.0d) {
			return Double.NaN;
		}
		return standardGramsPerLiter / standardArea;
	}

	public static double concentrationGramsPerLiter(double responseFactor, double sampleArea) {

		if(!Double.isFinite(responseFactor) || !Double.isFinite(sampleArea) || responseFactor <= 0.0d || sampleArea < 0.0d) {
			return Double.NaN;
		}
		return responseFactor * sampleArea;
	}
}
