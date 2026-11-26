package app.iptv

/**
 * Automatic metadata lookup is intentionally disabled.
 * MifaTV now uses only metadata explicitly supplied by the customer's playlist:
 * - tvg-logo for channel logos
 * - tvg-id / guideId for matching an explicitly configured XMLTV guide
 *
 * Keeping this function preserves the existing playlist-loading pipeline/API
 * without making any catalogue/network requests or inventing logos.
 */
fun MainActivity.enrichChannelsAutomatically(src: Src, input: List<Ch>): List<Ch> = input
