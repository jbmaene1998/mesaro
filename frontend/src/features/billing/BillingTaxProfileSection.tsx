import { useEffect, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { billingApi, type OwnerTaxProfile } from '@/api/billing';
import { useI18n } from '@/i18n';
import type { messages } from '@/i18n/messages';

function formatEuro(cents: number, locale: string) {
  return new Intl.NumberFormat(locale, { style: 'currency', currency: 'EUR' }).format(cents / 100);
}

function interpolate(template: string, values: Record<string, string>) {
  return Object.entries(values).reduce(
    (result, [key, value]) => result.split(`{${key}}`).join(value),
    template,
  );
}

export function BillingTaxProfileSection({ restaurantId }: { restaurantId: string | number }) {
  const { t, locale } = useI18n();
  const queryClient = useQueryClient();
  const profileQuery = useQuery({
    queryKey: ['billing', 'tax-profile', restaurantId],
    queryFn: () => billingApi.getTaxProfile(restaurantId),
  });

  const [country, setCountry] = useState('');
  const [legalName, setLegalName] = useState('');
  const [addressLine, setAddressLine] = useState('');
  const [city, setCity] = useState('');
  const [postalCode, setPostalCode] = useState('');
  const [vatNumber, setVatNumber] = useState('');
  const [saved, setSaved] = useState(false);

  useEffect(() => {
    const profile = profileQuery.data;
    if (!profile) {
      return;
    }
    setCountry(profile.country ?? '');
    setLegalName(profile.legalName ?? '');
    setAddressLine(profile.addressLine ?? '');
    setCity(profile.city ?? '');
    setPostalCode(profile.postalCode ?? '');
    setVatNumber(profile.vatNumber ?? '');
  }, [profileQuery.data]);

  const save = useMutation({
    mutationFn: () => billingApi.updateTaxProfile(restaurantId, {
      country: country.trim().toUpperCase(),
      legalName: legalName.trim(),
      addressLine: addressLine.trim(),
      city: city.trim(),
      postalCode: postalCode.trim(),
      vatNumber: vatNumber.trim() || undefined,
    }),
    onSuccess: async (profile) => {
      setSaved(true);
      queryClient.setQueryData(['billing', 'tax-profile', restaurantId], profile);
    },
  });

  const profile = profileQuery.data;
  const quote = profile ? quoteText(profile, locale, t) : null;

  return (
    <div className="rounded-xl border border-gray-200 bg-white p-6 shadow-sm">
      <h2 className="text-lg font-semibold text-gray-900">{t('billing.tax.title')}</h2>
      <p className="mt-1 text-sm text-gray-600">{t('billing.tax.vatHint')}</p>
      <div className="mt-4 grid gap-3 sm:grid-cols-2">
        <Field id="tax-country" label={t('billing.tax.country')} value={country} onChange={setCountry} maxLength={2} />
        <Field id="tax-legal-name" label={t('billing.tax.legalName')} value={legalName} onChange={setLegalName} />
        <Field id="tax-address" label={t('billing.tax.address')} value={addressLine} onChange={setAddressLine} className="sm:col-span-2" />
        <Field id="tax-city" label={t('billing.tax.city')} value={city} onChange={setCity} />
        <Field id="tax-postal" label={t('billing.tax.postalCode')} value={postalCode} onChange={setPostalCode} />
        <Field id="tax-vat" label={t('billing.tax.vatNumber')} value={vatNumber} onChange={setVatNumber} className="sm:col-span-2" />
      </div>
      <button
        type="button"
        onClick={() => save.mutate()}
        disabled={save.isPending}
        className="mt-4 rounded-lg bg-gray-900 px-4 py-2.5 text-sm font-semibold text-white hover:bg-gray-700 disabled:cursor-not-allowed disabled:opacity-50"
      >
        {save.isPending ? t('billing.tax.saving') : t('billing.tax.save')}
      </button>
      {saved && !save.isError && <p className="mt-3 text-sm text-gray-700">{t('billing.tax.saved')}</p>}
      {save.isError && <p className="mt-3 text-sm text-red-600">{t('billing.tax.saveError')}</p>}
      {profile?.vatValidationStatus === 'PENDING' && (
        <p className="mt-3 text-sm text-amber-800">{t('billing.tax.pending')}</p>
      )}
      {profile?.vatValidationStatus === 'INVALID' && (
        <p className="mt-3 text-sm text-amber-800">{t('billing.tax.invalid')}</p>
      )}
      {profile?.requireEuVatNumber && profile.vatValidationStatus !== 'VALID' && profile.country && profile.country !== 'ES' && (
        <p className="mt-3 text-sm text-gray-700">{t('billing.tax.requiredHint')}</p>
      )}
      {quote && <p className="mt-3 text-sm text-gray-800">{quote}</p>}
    </div>
  );
}

function quoteText(
  profile: OwnerTaxProfile,
  locale: string,
  t: (key: keyof typeof messages.en) => string,
) {
  const money = {
    net: formatEuro(profile.netCents, locale),
    vat: formatEuro(profile.vatCents, locale),
    gross: formatEuro(profile.grossCents, locale),
    mention: profile.reverseChargeMention ?? '',
  };
  if (profile.taxTreatment === 'REVERSE_CHARGE') {
    return interpolate(t('billing.tax.quoteReverse'), money);
  }
  if (profile.taxTreatment === 'OUT_OF_SCOPE') {
    return interpolate(t('billing.tax.quoteOutOfScope'), money);
  }
  return interpolate(t('billing.tax.quoteSpanish'), money);
}

function Field({
  id,
  label,
  value,
  onChange,
  maxLength,
  className,
}: {
  id: string;
  label: string;
  value: string;
  onChange: (value: string) => void;
  maxLength?: number;
  className?: string;
}) {
  return (
    <label htmlFor={id} className={`block text-sm ${className ?? ''}`}>
      <span className="font-medium text-gray-700">{label}</span>
      <input
        id={id}
        value={value}
        maxLength={maxLength}
        onChange={(event) => onChange(event.target.value)}
        className="mt-1 w-full rounded-lg border border-gray-300 px-3 py-2 text-sm text-gray-900"
      />
    </label>
  );
}
