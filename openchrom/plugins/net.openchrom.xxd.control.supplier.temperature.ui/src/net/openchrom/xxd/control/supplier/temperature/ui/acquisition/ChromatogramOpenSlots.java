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

import java.util.List;

import org.eclipse.chemclipse.logging.core.Logger;
import org.eclipse.chemclipse.support.ui.activator.ContextAddon;
import org.eclipse.e4.ui.model.application.MApplication;
import org.eclipse.e4.ui.model.application.ui.basic.MPart;
import org.eclipse.e4.ui.workbench.modeling.EModelService;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.MessageBox;
import org.eclipse.swt.widgets.Shell;

/**
 * Counts chromatogram editor tabs in the workbench and shows the operator
 * prompt when another one must not be opened.
 */
public final class ChromatogramOpenSlots {

	private static final Logger logger = Logger.getLogger(ChromatogramOpenSlots.class);

	private ChromatogramOpenSlots() {

	}

	public static int openCount() {

		try {
			EModelService modelService = ContextAddon.getModelService();
			MApplication application = ContextAddon.getApplication();
			if(modelService == null || application == null) {
				return 0;
			}
			List<MPart> parts = modelService.findElements(application, ChromatogramOpenLimit.EDITOR_PART_ID, MPart.class, null);
			return ChromatogramOpenLimit.count(idsOf(parts));
		} catch(RuntimeException | LinkageError e) {
			logger.warn("Could not count open chromatogram tabs", e);
			return 0;
		}
	}

	public static boolean canOpenAnother() {

		return ChromatogramOpenLimit.allowsAnother(openCount());
	}

	/**
	 * @return false when the window is full. The prompt is shown and no tab is closed.
	 */
	public static boolean refuseIfFull() {

		if(canOpenAnother()) {
			return false;
		}
		showPrompt();
		return true;
	}

	public static void showPrompt() {

		String text = ChromatogramOpenLimit.PROMPT;
		Display display = Display.getCurrent();
		if(display == null || display.isDisposed()) {
			display = Display.getDefault();
		}
		if(display == null || display.isDisposed()) {
			logger.warn(text);
			return;
		}
		if(display.getThread() != Thread.currentThread()) {
			Display ui = display;
			display.syncExec(() -> showPrompt(ui, text));
			return;
		}
		showPrompt(display, text);
	}

	private static void showPrompt(Display display, String text) {

		Shell shell = display.getActiveShell();
		if(shell == null || shell.isDisposed()) {
			Shell[] shells = display.getShells();
			if(shells != null) {
				for(Shell candidate : shells) {
					if(candidate != null && !candidate.isDisposed()) {
						shell = candidate;
						break;
					}
				}
			}
		}
		boolean created = false;
		if(shell == null || shell.isDisposed()) {
			shell = new Shell(display);
			created = true;
		}
		try {
			MessageBox box = new MessageBox(shell, SWT.ICON_INFORMATION | SWT.OK);
			box.setText("\u8c31\u56fe");
			box.setMessage(text);
			box.open();
		} catch(RuntimeException e) {
			logger.warn(text, e);
		} finally {
			if(created && shell != null && !shell.isDisposed()) {
				shell.dispose();
			}
		}
	}

	private static List<String> idsOf(List<MPart> parts) {

		if(parts == null || parts.isEmpty()) {
			return List.of();
		}
		java.util.ArrayList<String> ids = new java.util.ArrayList<>(parts.size());
		for(MPart part : parts) {
			if(part != null) {
				ids.add(part.getElementId());
			}
		}
		return ids;
	}
}
