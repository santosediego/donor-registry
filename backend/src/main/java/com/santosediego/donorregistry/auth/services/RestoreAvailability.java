package com.santosediego.donorregistry.auth.services;

/**
 * Whether a backup could be restored now. The first use only needs to ask: who answers (and how it knows
 * about donors) is not the business of this package, which knows nothing about them. Without an
 * implementation the answer is "no".
 */
public interface RestoreAvailability {

	/** True only with no administrator and no donors. Says nothing else. */
	boolean canRestore();
}
