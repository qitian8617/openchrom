/*******************************************************************************
 * Copyright (c) 2026 OpenChrom.
 *
 * This program and the accompanying materials are made
 * available under the terms of the Eclipse Public License 2.0
 * which is available at https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package net.openchrom.rcp.compilation.baijiu.ui.parts;

import org.eclipse.e4.core.di.annotations.Optional;
import org.eclipse.e4.ui.workbench.modeling.EPartService;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Composite;

import jakarta.annotation.PostConstruct;
import jakarta.inject.Inject;
import net.openchrom.rcp.compilation.baijiu.ui.lifecycle.BaijiuPlantNav;

/**
 * Plant-home host for 白酒分析 (样品→校正→定量→报告). Lives in the branding
 * bundle so E4 {@code @PostConstruct} runs here; the real
 * {@code BaijiuAnalysisShell} is loaded from baijiu.ui via OSGi
 * {@code Bundle.loadClass}. No Java type dependency on baijiu.ui.
 */
public class BaijiuAnalysisHomePart {

	private boolean created;
	private Composite body;
	private String shownPage;

	@Inject
	@Optional
	private EPartService partService;

	public BaijiuAnalysisHomePart() {

	}

	@Inject
	public BaijiuAnalysisHomePart(Composite parent) {

		create(parent);
	}

	@PostConstruct
	public void create(Composite parent) {

		if(created || parent == null || parent.isDisposed()) {
			return;
		}
		created = true;
		GridLayout layout = new GridLayout(1, false);
		layout.marginWidth = 8;
		layout.marginHeight = 8;
		parent.setLayout(layout);
		body = new Composite(parent, SWT.NONE);
		body.setLayout(new FillLayout());
		body.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
		try {
			BaijiuPlantNav.setSectionWatch(this::showPage);
			showPage();
			parent.layout(true, true);
		} catch(Throwable t) {
			BaijiuHomePanels.showError(parent, t);
		}
	}

	@org.eclipse.e4.ui.di.Focus
	public void selectRequestedTab() {

		showPage();
	}

	/**
	 * 校正 and 结果 share this part id. Each visit builds only its own page,
	 * so the operator does not see the other page's tabs.
	 */
	private void showPage() {

		if(body == null || body.isDisposed()) {
			return;
		}
		BaijiuPlantNav.Section active = BaijiuPlantNav.active();
		if(active != BaijiuPlantNav.Section.CALIBRATE && active != BaijiuPlantNav.Section.QUANT) {
			return;
		}
		String page = active == BaijiuPlantNav.Section.CALIBRATE ? "CALIBRATE" : "RESULT";
		if(page.equals(shownPage)) {
			return;
		}
		for(org.eclipse.swt.widgets.Control child : body.getChildren()) {
			child.dispose();
		}
		BaijiuHomePanels.createAnalysisPage(body, partService, page);
		shownPage = page;
		body.layout(true, true);
		body.redraw();
		org.eclipse.swt.widgets.Composite parent = body.getParent();
		if(parent != null && !parent.isDisposed()) {
			parent.layout(true, true);
			parent.redraw();
			parent.update();
		}
	}
}
