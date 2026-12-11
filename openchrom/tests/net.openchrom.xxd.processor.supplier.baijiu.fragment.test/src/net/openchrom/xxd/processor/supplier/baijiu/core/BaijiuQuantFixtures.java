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

import java.util.HashSet;
import java.util.Set;

/**
 * Test helpers for the "every quantified component needs an RF" gate.
 */
final class BaijiuQuantFixtures {

	private BaijiuQuantFixtures() {

	}

	static void seedUnitResponseFactors(BaijiuMethodSettings settings) {

		for(BaijiuCompound compound : settings.components()) {
			if(!settings.isQuantified(compound)) {
				continue;
			}
			if(BaijiuCalibrationGate.isValidResponseFactor(settings, settings.responseFactor(compound.getId()))) {
				continue;
			}
			settings.getResponseFactors().put(compound.getId(), 1.0d);
		}
	}

	static void quantifyOnly(BaijiuMethodSettings settings, String... ids) {

		Set<String> keep = new HashSet<>();
		if(ids != null) {
			for(String id : ids) {
				keep.add(id);
			}
		}
		for(BaijiuCompound compound : settings.components()) {
			settings.setQuantified(compound.getId(), keep.contains(compound.getId()));
		}
	}
}
