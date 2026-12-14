import { PRODUCT_NAME } from "@/lib/publicSite";
import { cn } from "@/lib/utils";

interface BrandLogoProps {
  className?: string;
  imageClassName?: string;
  alt?: string;
  variant?: "default" | "onDark";
}

export function BrandLogo({
  className,
  imageClassName,
  alt = PRODUCT_NAME,
  variant = "default"
}: BrandLogoProps) {
  return (
    <span className={cn("inline-flex items-center justify-center", className)}>
      <img
        src={variant === "onDark" ? "/brand/agasari-wordmark-on-dark.svg" : "/brand/agasari-wordmark.svg"}
        alt={alt}
        className={cn("mx-auto h-12 w-auto max-w-full object-contain object-center", imageClassName)}
      />
    </span>
  );
}
