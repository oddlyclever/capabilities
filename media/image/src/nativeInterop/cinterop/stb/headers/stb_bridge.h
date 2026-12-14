/*
 * The few calls media-image makes into stb on Linux and Windows, each taking and returning plain buffers so the
 * Kotlin side needs no callbacks. Every buffer returned is the caller's, released with media_image_stb_free.
 */
#ifndef MEDIA_IMAGE_STB_BRIDGE_H
#define MEDIA_IMAGE_STB_BRIDGE_H

#ifdef __cplusplus
extern "C" {
#endif

/* Decodes a JPEG, a PNG or a GIF's first frame to straight RGBA, 4 bytes a pixel; NULL when it cannot. */
unsigned char *media_image_stb_decode(const unsigned char *bytes, int length, int *width, int *height);

/* Encodes RGBA as a baseline JPEG at quality 1 to 100, dropping alpha; NULL when it cannot. */
unsigned char *media_image_stb_encode_jpeg(const unsigned char *rgba, int width, int height, int quality, int *length);

/* Encodes RGBA as a PNG; NULL when it cannot. */
unsigned char *media_image_stb_encode_png(const unsigned char *rgba, int width, int height, int *length);

/* Why the last decode on this thread failed, or NULL. */
const char *media_image_stb_failure(void);

void media_image_stb_free(void *buffer);

#ifdef __cplusplus
}
#endif

#endif
