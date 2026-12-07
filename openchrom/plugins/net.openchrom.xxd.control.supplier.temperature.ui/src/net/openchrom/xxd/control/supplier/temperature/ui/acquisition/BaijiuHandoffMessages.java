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
 * Operator copy for the acquire → Baijiu workbench handoff.
 */
public final class BaijiuHandoffMessages {

	public static final String FEATURE_ID = "net.openchrom.xxd.processor.supplier.baijiu.feature";
	public static final String BUNDLE_ID = "net.openchrom.xxd.processor.supplier.baijiu.ui";

	private BaijiuHandoffMessages() {
	}

	public static String buttonLabel(boolean chinese) {

		return chinese ? "结果" : "Results";
	}

	public static String closeLabel(boolean chinese) {

		return chinese ? "关闭" : "Close";
	}

	public static String autoOpenLabel(boolean chinese) {

		return chinese ? "保存后自动打开结果" : "After save, open Results automatically";
	}

	public static String dialogHint(boolean chinese) {

		return chinese ? "可点「结果」将该谱图交给结果（推荐积分 → 定量 → GB 2757）。" : "Click Results to hand this chromatogram to Results (integrate → quantify → GB 2757).";
	}

	public static String pluginMissing(boolean chinese) {

		if(chinese) {
			return "未安装或未启用结果功能。请安装并启用后再打开。反向控制不受影响。";
		}
		return "Results is not installed or not enabled. Install and enable it, then retry. Reverse-control is unchanged.";
	}

	public static String openSequenceLabel(boolean chinese) {

		return chinese ? "打开序列" : "Open sequence";
	}

	public static String pluginMissingBilingual() {

		return pluginMissing(true) + "\n" + pluginMissing(false);
	}

	public static String openedStatus(String path, boolean chinese) {

		String location = path == null ? "" : path;
		return chinese ? "采集状态: 已保存并打开结果 " + location : "Acquisition: saved and opened in Results " + location;
	}

	public static String failed(String detail, boolean chinese) {

		String text = detail == null || detail.isBlank() ? "" : detail;
		if(chinese) {
			return text.isEmpty() ? "无法打开结果。" : text;
		}
		return text.isEmpty() ? "Could not open Results." : text;
	}
}
