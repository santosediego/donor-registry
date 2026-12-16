package com.santosediego.donorregistry.config;

import com.santosediego.donorregistry.services.exceptions.NullCharacterException;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.deser.jdk.StringDeserializer;

/**
 * The normal String deserializer of Jackson, refusing U+0000. Every String of every JSON body goes
 * through it, so a text field created tomorrow is protected without anyone remembering to annotate it.
 */
class NullRejectingStringDeserializer extends StringDeserializer {

	@Override
	public String deserialize(JsonParser parser, DeserializationContext context) {
		String value = super.deserialize(parser, context);
		if (value != null && value.indexOf('\u0000') >= 0) {
			throw new NullCharacterException();
		}
		return value;
	}
}
