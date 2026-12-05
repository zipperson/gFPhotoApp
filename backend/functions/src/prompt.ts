/** The scene context the app sends along with the frame. */
export interface SceneInput {
  /** Base64 JPEG, no data-URL prefix. */
  image: string;
  styleName: string;
  styleTagline: string;
  ruleSummary: string;
  styleBrief: string;
  /** Set in Group mode: faces in view (0 = none seen yet). */
  groupSize?: number;
}

export const MODEL = "gpt-4o-mini";

export const SYSTEM_PROMPT =
  "You are a professional photographer giving quick, practical framing and " +
  "lighting coaching for phone photos. Be concise and encouraging.";

/** Extra instructions for Group mode; empty for a single-person shot. */
function groupBlock(input: SceneInput): string {
  if (input.groupSize === undefined) return "";
  const who = input.groupSize >= 2 ? `${input.groupSize} people` : "a group of people";
  return (
    `THIS IS A GROUP PHOTO of ${who}, not a single subject. The "target" box ` +
    "must enclose EVERY person, from the top of the heads to at least the " +
    "waist. Prioritise: everyone fully inside the frame and not cropped at " +
    "an edge, the group centred, space above the highest head, nobody hidden " +
    "behind someone else, and a background that does not cut through heads. " +
    'In "cameraMovement", say how to fit everyone (step back, shift, tilt), ' +
    "and name anyone who is cut off.\n\n"
  );
}

export function buildPrompt(input: SceneInput): string {
  return (
    `The user is composing a photo in the "${input.styleName}" style\n` +
    `(${input.styleTagline}). Our on-device analysis currently reads:\n` +
    `${input.ruleSummary}.\n\n` +
    `STYLE GUIDE for "${input.styleName}": ${input.styleBrief}\n` +
    "Your advice and the target box MUST follow this style guide.\n\n" +
    groupBlock(input) +
    "Look at the image and give concise, practical guidance to improve this\n" +
    "exact shot for that style. Focus on how to MOVE THE CAMERA/PHONE and the\n" +
    "scene, not editing. Call out lighting and background issues.\n\n" +
    "Respond with a JSON object with these fields:\n" +
    '- "cameraMovement": (string) the single most important camera/positioning change\n' +
    '- "lighting": (string) one lighting observation + fix\n' +
    '- "background": (string) one background/environment observation + fix\n' +
    '- "overall": (string) a one-line overall tip\n' +
    '- "target": (object) where the SUBJECT should be placed in the final frame,\n' +
    '  as normalized coordinates 0..1 with keys "left","top","right","bottom"\n' +
    "  (0,0 = top-left of the image; 1,1 = bottom-right). Give your best\n" +
    "  estimate of the ideal subject box for this style.\n" +
    "Keep each text field to one short sentence, friendly and specific."
  );
}

/** The full chat-completions request body. */
export function buildRequest(input: SceneInput): Record<string, unknown> {
  return {
    model: MODEL,
    max_tokens: 400,
    temperature: 0.4,
    response_format: { type: "json_object" },
    messages: [
      { role: "system", content: SYSTEM_PROMPT },
      {
        role: "user",
        content: [
          { type: "text", text: buildPrompt(input) },
          {
            type: "image_url",
            // "low" keeps the image cost small and fixed; framing advice doesn't need pixel detail.
            image_url: { url: `data:image/jpeg;base64,${input.image}`, detail: "low" },
          },
        ],
      },
    ],
  };
}

const MAX_IMAGE_CHARS = 2_000_000; // about 1.5 MB of JPEG
const MAX_TEXT_CHARS = 1_000;

/** Validates what the app sent. Throws [InputError] with a safe message. */
export class InputError extends Error {}

export function parseSceneInput(data: unknown): SceneInput {
  if (typeof data !== "object" || data === null) throw new InputError("Missing request.");
  const d = data as Record<string, unknown>;

  const text = (key: string): string => {
    const v = d[key];
    if (typeof v !== "string") throw new InputError(`Missing ${key}.`);
    if (v.length > MAX_TEXT_CHARS) throw new InputError(`${key} is too long.`);
    return v;
  };

  const image = d["image"];
  if (typeof image !== "string" || image.length === 0) throw new InputError("Missing image.");
  if (image.length > MAX_IMAGE_CHARS) throw new InputError("The photo is too large.");
  if (!/^[A-Za-z0-9+/=]+$/.test(image)) throw new InputError("The photo isn't valid.");

  let groupSize: number | undefined;
  if (d["groupSize"] !== undefined) {
    const g = d["groupSize"];
    if (typeof g !== "number" || !Number.isInteger(g) || g < 0 || g > 50) {
      throw new InputError("groupSize is invalid.");
    }
    groupSize = g;
  }

  return {
    image,
    styleName: text("styleName"),
    styleTagline: text("styleTagline"),
    ruleSummary: text("ruleSummary"),
    styleBrief: text("styleBrief"),
    groupSize,
  };
}
