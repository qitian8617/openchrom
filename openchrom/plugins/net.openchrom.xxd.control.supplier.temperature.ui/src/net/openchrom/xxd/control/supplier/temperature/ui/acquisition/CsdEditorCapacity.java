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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import org.eclipse.chemclipse.csd.model.core.IChromatogramCSD;
import org.eclipse.chemclipse.logging.core.Logger;
import org.eclipse.chemclipse.support.ui.activator.ContextAddon;
import org.eclipse.chemclipse.support.ui.workbench.EditorSupport;
import org.eclipse.chemclipse.ux.extension.xxd.ui.editors.ChromatogramEditorCSD;
import org.eclipse.e4.ui.model.application.ui.basic.MPart;
import org.eclipse.e4.ui.model.application.ui.basic.MPartStack;
import org.eclipse.e4.ui.workbench.modeling.EPartService;
import org.eclipse.e4.ui.workbench.modeling.IPartListener;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.swt.widgets.Display;

public final class CsdEditorCapacity {

	private static final Logger logger = Logger.getLogger(CsdEditorCapacity.class);
	private static final int MAX_OPEN_CSD_EDITORS = 8;
	private static final Map<MPart, Long> lastActivated = new WeakHashMap<>();
	private static EPartService observedPartService;

	private CsdEditorCapacity() {
	}

	public static void activated(MPart part) {

		if(part != null) {
			lastActivated.put(part, System.currentTimeMillis());
		}
	}

	public static boolean ensureCapacity(MPartStack partStack) {

		if(partStack == null) {
			return false;
		}
		EPartService partService = ContextAddon.getWindowPartService();
		trackActivations(partService);
		List<MPart> editors = new ArrayList<>();
		for(org.eclipse.e4.ui.model.application.ui.basic.MStackElement element : partStack.getChildren()) {
			if(element instanceof MPart part && ChromatogramEditorCSD.ID.equals(part.getElementId())) {
				editors.add(part);
			}
		}
		while(editors.size() >= MAX_OPEN_CSD_EDITORS) {
			MPart active = partStack.getSelectedElement() instanceof MPart part ? part : null;
			activated(active);
			IChromatogramCSD live = RealtimeAcquisitionManager.getInstance().isRunActive() ? RealtimeAcquisitionManager.getInstance().getChromatogram() : null;
			MPart candidate = selectEditorToClose(editors, active, live);
			if(candidate == null || partService == null) {
				showLimitMessage();
				return false;
			}
			try {
				partService.hidePart(candidate, true);
				lastActivated.remove(candidate);
				editors.remove(candidate);
				logger.info("Closed least recently used saved CSD editor: " + candidate.getLabel());
			} catch(RuntimeException e) {
				logger.warn("Failed to close saved CSD editor: " + candidate.getLabel(), e);
				showLimitMessage();
				return false;
			}
		}
		return true;
	}

	private static MPart selectEditorToClose(List<MPart> candidates, MPart active, IChromatogramCSD live) {

		MPart selected = null;
		long oldest = Long.MAX_VALUE;
		if(candidates == null) {
			return null;
		}
		for(MPart part : candidates) {
			if(part == null || !ChromatogramEditorCSD.ID.equals(part.getElementId()) || part == active || part.isDirty() || (live != null && part.getObject() == live) || !hasSavedFile(part)) {
				continue;
			}
			long timestamp = lastActivated.getOrDefault(part, 0L);
			if(timestamp < oldest) {
				oldest = timestamp;
				selected = part;
			}
		}
		return selected;
	}

	private static boolean hasSavedFile(MPart part) {

		Object object = part.getObject();
		if(object instanceof IChromatogramCSD chromatogram) {
			return chromatogram.getFile() != null;
		}
		if(object instanceof Map<?, ?> map && (map.get(EditorSupport.MAP_FILE) != null || map.get(CsdNativeEditorSupport.FILE_KEY) != null)) {
			return true;
		}
		return savedPath(part.getTransientData().get(CsdNativeEditorSupport.SAVED_FILE_KEY)) != null
				|| savedPath(part.getPersistedState().get(CsdNativeEditorSupport.SAVED_FILE_KEY)) != null
				|| savedPath(part.getTransientData().get(CsdNativeEditorSupport.FILE_KEY)) != null
				|| savedPath(part.getPersistedState().get(CsdNativeEditorSupport.FILE_KEY)) != null;
	}

	private static String savedPath(Object value) {

		return value instanceof String path && !path.isBlank() ? path : null;
	}

	private static void trackActivations(EPartService partService) {

		if(partService == null || observedPartService == partService) {
			return;
		}
		synchronized(CsdEditorCapacity.class) {
			if(observedPartService != null) {
				return;
			}
			observedPartService = partService;
			partService.addPartListener(new IPartListener() {

				@Override
				public void partActivated(MPart part) {

					activated(part);
				}

				@Override
				public void partBroughtToTop(MPart part) {

					activated(part);
				}

				@Override
				public void partDeactivated(MPart part) {
				}

				@Override
				public void partHidden(MPart part) {
				}

				@Override
				public void partVisible(MPart part) {
				}
			});
		}
	}

	private static void showLimitMessage() {

		Display display = Display.getDefault();
		if(display == null || display.isDisposed()) {
			return;
		}
		MessageDialog.openInformation(display.getActiveShell(), "谱图数量已达上限",
				"已达到 8 张谱图上限。没有可自动关闭的已保存且未修改页签，请先手动关闭一个不再需要的页签。");
	}
}
