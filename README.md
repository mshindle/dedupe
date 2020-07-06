# dedupe

A kafka stream that de-duplicates the input stream and writes to the output stream. The K/V is assumed to be strings for both, but it can be easily modified. Uses a kafka state store to determine what has already been processed.