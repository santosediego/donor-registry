package com.santosediego.donorregistry.backup.services;

/** Turns the backup password into the 32 byte key. An interface so the tests can see whether it was called. */
public interface KeyDeriver {

	/** The caller erases the returned array as soon as the cipher has its own copy. */
	byte[] derive(byte[] password, BackupHeader header);
}
