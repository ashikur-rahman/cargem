/**
 * Attachment rules and the browser's compression of photos before upload (ADR-131). Photos are
 * scaled to at most 2,000 pixels on the long side and re-encoded as JPEG; a PNG with transparency
 * stays PNG. PDFs are sent as they are. The server re-encodes every image again and strips EXIF.
 */

export const MAX_FILES = 5;
export const MAX_FILE_BYTES = 10 * 1024 * 1024;
export const MAX_TOTAL_BYTES = 20 * 1024 * 1024;
export const ACCEPT = "image/jpeg,image/png,application/pdf";
export const MAX_EDGE = 2000;
export const JPEG_QUALITY = 0.82;

const TYPES = new Set(["image/jpeg", "image/png", "application/pdf"]);

export function accepted(file: File): boolean {
  return TYPES.has(file.type);
}

/** The size to scale to so the long side is at most {@code maxEdge}; never enlarges. */
export function targetSize(
  width: number,
  height: number,
  maxEdge = MAX_EDGE,
): { width: number; height: number } {
  const scale = Math.min(1, maxEdge / Math.max(width, height));
  return {
    width: Math.max(1, Math.round(width * scale)),
    height: Math.max(1, Math.round(height * scale)),
  };
}

/** `380 KB`, `4.2 MB`. */
export function formatBytes(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${Math.round(bytes / 1024)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

/** The name with its extension changed, for a PNG that became a JPEG. */
export function withExtension(name: string, extension: string): string {
  const dot = name.lastIndexOf(".");
  return `${dot > 0 ? name.slice(0, dot) : name}.${extension}`;
}

function hasTransparency(
  context: CanvasRenderingContext2D,
  width: number,
  height: number,
): boolean {
  const data = context.getImageData(0, 0, width, height).data;
  for (let i = 3; i < data.length; i += 16) {
    if (data[i]! < 255) return true;
  }
  return false;
}

function toBlob(
  canvas: HTMLCanvasElement,
  type: string,
  quality?: number,
): Promise<Blob | null> {
  return new Promise((resolve) => canvas.toBlob(resolve, type, quality));
}

/**
 * A photo made smaller for sending; anything else, or a photo the browser cannot read, is returned
 * unchanged. The smaller of the original and the compressed copy is kept.
 */
export async function compressImage(file: File): Promise<File> {
  if (file.type !== "image/jpeg" && file.type !== "image/png") return file;
  let bitmap: ImageBitmap;
  try {
    bitmap = await createImageBitmap(file, { imageOrientation: "from-image" });
  } catch {
    return file;
  }
  const { width, height } = targetSize(bitmap.width, bitmap.height);
  const canvas = document.createElement("canvas");
  canvas.width = width;
  canvas.height = height;
  const context = canvas.getContext("2d");
  if (!context) return file;
  context.drawImage(bitmap, 0, 0, width, height);
  bitmap.close();
  const keepPng =
    file.type === "image/png" && hasTransparency(context, width, height);
  if (!keepPng) {
    // JPEG has no transparency: paint white under the picture rather than black.
    context.globalCompositeOperation = "destination-over";
    context.fillStyle = "white";
    context.fillRect(0, 0, width, height);
  }
  const blob = await toBlob(
    canvas,
    keepPng ? "image/png" : "image/jpeg",
    keepPng ? undefined : JPEG_QUALITY,
  );
  if (!blob || blob.size >= file.size) return file;
  const name = keepPng ? file.name : withExtension(file.name, "jpg");
  return new File([blob], name, {
    type: blob.type,
    lastModified: file.lastModified,
  });
}
