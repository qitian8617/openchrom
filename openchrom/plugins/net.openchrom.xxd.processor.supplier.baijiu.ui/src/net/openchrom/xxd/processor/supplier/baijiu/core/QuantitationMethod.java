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
 * Operator quantitative method. Default is single-point calibration, which
 * stays external standard until the method designates an internal standard.
 */
public enum QuantitationMethod {

	NORMALIZATION("\u5f52\u4e00"), //
	CORRECTED_NORMALIZATION("\u6821\u6b63\u5f52\u4e00"), //
	SINGLE_POINT("\u5355\u70b9\u6821\u6b63"), //
	MULTI_POINT("\u591a\u70b9\u6821\u6b63");

	private final String label;

	QuantitationMethod(String label) {

		this.label = label;
	}

	public String label() {

		return label;
	}

	public static QuantitationMethod fromLabel(String text) {

		if(text == null || text.isBlank()) {
			return SINGLE_POINT;
		}
		String trimmed = text.trim();
		for(QuantitationMethod method : values()) {
			if(method.label.equals(trimmed) || method.name().equalsIgnoreCase(trimmed)) {
				return method;
			}
		}
		return SINGLE_POINT;
	}
}
