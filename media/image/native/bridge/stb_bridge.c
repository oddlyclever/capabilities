/*
 * stb's decoder and encoder, compiled once into libstb.a, and the bridge media-image calls; downsizing is Kotlin. stb
 * is compiled static, so only the media_image_stb_ calls are exported: a consumer's binary that links another copy of
 * stb, with other options, keeps its own. Only the formats media-image decodes with stb are built in: WebP is decoded
 * by media-webp's libwebp, and stb has no WebP decoder anyway. Neither library touches files, since media-image reads
 * its own bytes.
 */
#include <limits.h>
#include <stdlib.h>
#include <string.h>

#define STBI_ONLY_JPEG
#define STBI_ONLY_PNG
#define STBI_ONLY_GIF
#define STBI_NO_STDIO
#define STB_IMAGE_STATIC
#define STB_IMAGE_IMPLEMENTATION
#include "stb_image.h"

#define STBI_WRITE_NO_STDIO
#define STB_IMAGE_WRITE_STATIC
#define STB_IMAGE_WRITE_IMPLEMENTATION
#include "stb_image_write.h"

#include "stb_bridge.h"

unsigned char *media_image_stb_decode(const unsigned char *bytes, int length, int *width, int *height) {
    int channels = 0;
    return stbi_load_from_memory(bytes, length, width, height, &channels, 4);
}

typedef struct {
    unsigned char *data;
    int length;
    int capacity;
    int failed;
} Buffer;

static void append(void *context, void *data, int size) {
    Buffer *buffer = (Buffer *) context;
    if (buffer->failed) return;
    if (size < 0 || buffer->length > INT_MAX - size) { buffer->failed = 1; return; }
    if (buffer->length + size > buffer->capacity) {
        /* Doubled until it fits, capped at INT_MAX rather than overflowing into a negative size. */
        int capacity = buffer->capacity ? buffer->capacity : 64 * 1024;
        while (capacity < buffer->length + size) capacity = capacity > INT_MAX / 2 ? INT_MAX : capacity * 2;
        unsigned char *grown = (unsigned char *) realloc(buffer->data, (size_t) capacity);
        if (!grown) { buffer->failed = 1; return; }
        buffer->data = grown;
        buffer->capacity = capacity;
    }
    memcpy(buffer->data + buffer->length, data, (size_t) size);
    buffer->length += size;
}

static unsigned char *finish(Buffer *buffer, int written, int *length) {
    if (!written || buffer->failed) { free(buffer->data); return NULL; }
    *length = buffer->length;
    return buffer->data;
}

unsigned char *media_image_stb_encode_jpeg(const unsigned char *rgba, int width, int height, int quality, int *length) {
    Buffer buffer = {0};
    return finish(&buffer, stbi_write_jpg_to_func(append, &buffer, width, height, 4, rgba, quality), length);
}

unsigned char *media_image_stb_encode_png(const unsigned char *rgba, int width, int height, int *length) {
    Buffer buffer = {0};
    return finish(&buffer, stbi_write_png_to_func(append, &buffer, width, height, 4, rgba, width * 4), length);
}

const char *media_image_stb_failure(void) {
    return stbi_failure_reason();
}

void media_image_stb_free(void *buffer) {
    free(buffer);
}
