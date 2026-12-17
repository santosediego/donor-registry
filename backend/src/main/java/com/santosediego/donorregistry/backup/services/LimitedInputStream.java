package com.santosediego.donorregistry.backup.services;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;

import com.santosediego.donorregistry.backup.services.exceptions.BackupInvalidContentException;

/** Stops a stream that gives more bytes than the limit: a gzip that expands without end (a "zip bomb"). */
final class LimitedInputStream extends FilterInputStream {

	private final long limit;
	private long count;

	LimitedInputStream(InputStream in, long limit) {
		super(in);
		this.limit = limit;
	}

	private void count(long bytes) {
		if (bytes > 0) {
			count += bytes;
			if (count > limit) {
				throw new BackupInvalidContentException("O conteúdo do backup é grande demais depois de descompactado.");
			}
		}
	}

	@Override
	public int read() throws IOException {
		int value = super.read();
		if (value >= 0) {
			count(1);
		}
		return value;
	}

	@Override
	public int read(byte[] buffer, int offset, int length) throws IOException {
		int read = super.read(buffer, offset, length);
		count(read);
		return read;
	}
}
