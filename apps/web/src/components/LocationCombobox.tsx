import { useEffect, useId, useRef, useState } from 'react';
import { MapPin, X } from 'lucide-react';
import { searchLocations } from '../lib/api';
import { cn } from '../lib/utils';
import type { LocationSuggestion } from '../types/api';
import { Badge } from './ui/badge';
import { Input } from './ui/input';

interface LocationComboboxProps {
  id: string;
  name: string;
  value: string;
  placeholder?: string;
  required?: boolean;
  onChange: (value: string) => void;
}

export function LocationCombobox({
  id,
  name,
  value,
  placeholder,
  required,
  onChange,
}: LocationComboboxProps) {
  const listboxId = useId();
  const [open, setOpen] = useState(false);
  const [suggestions, setSuggestions] = useState<LocationSuggestion[]>([]);
  const [activeIndex, setActiveIndex] = useState(-1);
  const [loading, setLoading] = useState(false);
  const containerRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!open) return;
    const controller = new AbortController();
    const timer = window.setTimeout(async () => {
      setLoading(true);
      try {
        const res = await searchLocations(value, 7, controller.signal);
        if (!controller.signal.aborted) {
          setSuggestions(res.results);
          setActiveIndex(res.results.length > 0 ? 0 : -1);
        }
      } catch {
        if (!controller.signal.aborted) {
          setSuggestions([]);
        }
      } finally {
        if (!controller.signal.aborted) {
          setLoading(false);
        }
      }
    }, 180);

    return () => {
      window.clearTimeout(timer);
      controller.abort();
    };
  }, [value, open]);

  useEffect(() => {
    function handleOutsideClick(e: MouseEvent) {
      if (containerRef.current && !containerRef.current.contains(e.target as Node)) {
        setOpen(false);
      }
    }
    document.addEventListener('mousedown', handleOutsideClick);
    return () => document.removeEventListener('mousedown', handleOutsideClick);
  }, []);

  function pickSuggestion(item: LocationSuggestion) {
    onChange(item.name);
    setOpen(false);
    setActiveIndex(-1);
  }

  function handleKeyDown(e: React.KeyboardEvent<HTMLInputElement>) {
    if (!open && (e.key === 'ArrowDown' || e.key === 'ArrowUp')) {
      setOpen(true);
      return;
    }
    if (!open) return;

    if (e.key === 'ArrowDown') {
      e.preventDefault();
      setActiveIndex((prev) => (suggestions.length === 0 ? -1 : (prev + 1) % suggestions.length));
    } else if (e.key === 'ArrowUp') {
      e.preventDefault();
      setActiveIndex((prev) =>
        suggestions.length === 0 ? -1 : (prev - 1 + suggestions.length) % suggestions.length
      );
    } else if (e.key === 'Enter' && activeIndex >= 0 && suggestions[activeIndex]) {
      e.preventDefault();
      pickSuggestion(suggestions[activeIndex]);
    } else if (e.key === 'Escape') {
      setOpen(false);
    }
  }

  return (
    <div ref={containerRef} className="relative">
      <div className="relative">
        <MapPin
          className="pointer-events-none absolute left-2.5 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-muted-foreground"
          aria-hidden="true"
        />
        <Input
          id={id}
          name={name}
          role="combobox"
          aria-autocomplete="list"
          aria-expanded={open}
          aria-controls={open ? listboxId : undefined}
          aria-activedescendant={activeIndex >= 0 ? `${listboxId}-opt-${activeIndex}` : undefined}
          autoComplete="off"
          placeholder={placeholder}
          required={required}
          value={value}
          onFocus={() => setOpen(true)}
          onChange={(e) => {
            onChange(e.target.value);
            if (!open) setOpen(true);
          }}
          onKeyDown={handleKeyDown}
          className="pl-8 pr-8"
        />
        {value ? (
          <button
            type="button"
            aria-label={`Clear ${name}`}
            onMouseDown={(e) => {
              e.preventDefault();
              onChange('');
              setOpen(true);
            }}
            className="absolute right-2 top-1/2 -translate-y-1/2 rounded p-0.5 text-muted-foreground hover:bg-secondary hover:text-foreground focus-visible:outline-2 focus-visible:outline-ring"
          >
            <X className="h-3.5 w-3.5" aria-hidden="true" />
          </button>
        ) : null}
      </div>

      {open && (loading || suggestions.length > 0 || value.trim().length >= 2) ? (
        <ul
          id={listboxId}
          role="listbox"
          className="absolute z-40 mt-1 max-h-60 w-full overflow-y-auto rounded-lg border border-border bg-popover p-1 shadow-lg"
        >
          {loading && suggestions.length === 0 ? (
            <li className="px-3 py-2 text-xs text-muted-foreground">Searching stations &amp; cities…</li>
          ) : suggestions.length === 0 ? (
            <li className="px-3 py-2 text-xs text-muted-foreground">
              No curated match — you can continue with &ldquo;{value.trim()}&rdquo;.
            </li>
          ) : (
            suggestions.map((item, idx) => {
              const active = idx === activeIndex;
              return (
                <li
                  key={`${item.name}-${item.code ?? item.lat}-${idx}`}
                  id={`${listboxId}-opt-${idx}`}
                  role="option"
                  aria-selected={active}
                  onMouseDown={(e) => {
                    e.preventDefault();
                    pickSuggestion(item);
                  }}
                  onMouseEnter={() => setActiveIndex(idx)}
                  className={cn(
                    'flex cursor-pointer items-center justify-between gap-2 rounded-md px-2.5 py-2 text-sm transition-colors',
                    active ? 'bg-secondary text-foreground' : 'text-foreground hover:bg-secondary/60'
                  )}
                >
                  <div className="min-w-0">
                    <p className="truncate font-medium">{item.name}</p>
                    {item.state ? <p className="truncate text-[11px] text-muted-foreground">{item.state}</p> : null}
                  </div>
                  <div className="flex shrink-0 items-center gap-1.5">
                    {item.code ? (
                      <Badge variant="outline" className="font-mono text-[10px]">
                        {item.code}
                      </Badge>
                    ) : (
                      <span className="text-[10px] text-muted-foreground">City</span>
                    )}
                  </div>
                </li>
              );
            })
          )}
        </ul>
      ) : null}
    </div>
  );
}
