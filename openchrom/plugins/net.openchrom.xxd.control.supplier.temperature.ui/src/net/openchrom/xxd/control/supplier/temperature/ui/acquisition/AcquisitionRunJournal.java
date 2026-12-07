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

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Append-only copy of the points already stored on the chromatogram.
 * A crash keeps this file; the run still finalizes to {@code .ocb}.
 */
public final class AcquisitionRunJournal implements AutoCloseable {

	private final Path file;
	private final BufferedWriter writer;

	private AcquisitionRunJournal(Path file, BufferedWriter writer) {

		this.file = file;
		this.writer = writer;
	}

	public static AcquisitionRunJournal open(Path directory, String stem) throws IOException {

		Path folder = directory == null ? AcquisitionChromatogramStore.resolveDirectory() : directory;
		Files.createDirectories(folder);
		String safe = AcquisitionChromatogramStore.sanitizeFileName(stem);
		if(safe.isBlank()) {
			safe = AcquisitionRunNames.DEFAULT_STEM;
		}
		Path file = folder.resolve(safe + ".acq.tsv");
		int suffix = 1;
		while(Files.exists(file)) {
			file = folder.resolve(safe + "_" + suffix + ".acq.tsv");
			suffix++;
		}
		BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8);
		writer.write("# retentionTimeMs\tsignal");
		writer.newLine();
		writer.flush();
		return new AcquisitionRunJournal(file, writer);
	}

	public Path file() {

		return file;
	}

	public void append(AcquisitionPoint point) throws IOException {

		if(point == null) {
			return;
		}
		writer.write(Integer.toString(Math.max(0, point.retentionTimeMs())));
		writer.write('\t');
		writer.write(String.format(Locale.ROOT, "%.8f", point.signal()));
		writer.newLine();
		writer.flush();
	}

	@Override
	public void close() throws IOException {

		writer.close();
	}
}
