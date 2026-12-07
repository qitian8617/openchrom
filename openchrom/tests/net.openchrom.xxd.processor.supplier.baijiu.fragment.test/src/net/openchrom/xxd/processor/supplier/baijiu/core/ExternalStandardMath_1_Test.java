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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

public class ExternalStandardMath_1_Test {

	@Test
	public void responseFactorIsStandardConcentrationOverArea() {

		double hand = 2.0d / 400.0d;
		assertEquals(hand, ExternalStandardMath.responseFactor(2.0d, 400.0d), 0.0d);
		assertEquals(hand * 100.0d, ExternalStandardMath.concentrationGramsPerLiter(hand, 100.0d), 0.0d);
	}

	@Test
	public void nonPositiveInputsAreNotAFactor() {

		assertTrue(Double.isNaN(ExternalStandardMath.responseFactor(0.0d, 400.0d)));
		assertTrue(Double.isNaN(ExternalStandardMath.responseFactor(2.0d, 0.0d)));
		assertTrue(Double.isNaN(ExternalStandardMath.concentrationGramsPerLiter(Double.NaN, 100.0d)));
		assertTrue(Double.isNaN(ExternalStandardMath.concentrationGramsPerLiter(-1.0d, 100.0d)));
	}
}
