package com.santosediego.donorregistry.backup.config;

import java.security.SecureRandom;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.unit.DataSize;

import com.santosediego.donorregistry.backup.services.Argon2KeyDeriver;
import com.santosediego.donorregistry.backup.services.BackupCipher;
import com.santosediego.donorregistry.backup.services.BackupLimits;
import com.santosediego.donorregistry.backup.services.KeyDeriver;

@Configuration(proxyBeanMethods = false)
public class BackupConfig {

	@Bean
	KeyDeriver keyDeriver() {
		return new Argon2KeyDeriver();
	}

	@Bean
	BackupCipher backupCipher(KeyDeriver deriver) {
		return new BackupCipher(deriver, new SecureRandom());
	}

	@Bean
	BackupLimits backupLimits(@Value("${app.backup.max-file-size}") DataSize maxFile,
			@Value("${app.backup.max-uncompressed-size}") DataSize maxUncompressed) {
		return new BackupLimits(maxFile.toBytes(), maxUncompressed.toBytes());
	}
}
