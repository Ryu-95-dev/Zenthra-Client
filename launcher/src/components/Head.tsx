import { User } from 'lucide-react';

/** The face of a Minecraft skin, cut out of its texture (face, then hat on top). */
export function Head({ skin, size = 18 }: { skin: string | null; size?: number }) {
  if (!skin) return <User size={size} />;
  const image = `url("${skin}")`;
  return (
    <span
      className="head"
      style={{
        width: size,
        height: size,
        backgroundImage: `${image}, ${image}`,
        backgroundSize: `${size * 8}px auto`,
        backgroundPosition: `${-size * 5}px ${-size}px, ${-size}px ${-size}px`,
      }}
    />
  );
}
