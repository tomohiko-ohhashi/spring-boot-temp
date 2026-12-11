"use client";

import { useId, useState, type FormEvent } from "react";
import { toast } from "sonner";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Field, FieldDescription, FieldError, FieldGroup, FieldLabel } from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import { Skeleton } from "@/components/ui/skeleton";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import { ApiError } from "@/lib/api/problem";
import {
  type AdminProduct,
  type ProductInput,
  useAdminProducts,
  useCreateProduct,
  useUpdateProduct,
} from "@/lib/queries";

const yen = new Intl.NumberFormat("ja-JP", { style: "currency", currency: "JPY" });

/**
 * A typical master maintenance screen: search, a list, and one form that adds or edits. Products
 * are never deleted; "Selling" off hides one from the shop and keeps old carts valid.
 */
export function AdminProductsView() {
  const [query, setQuery] = useState("");
  const [page, setPage] = useState(0);
  const [editing, setEditing] = useState<AdminProduct | "new" | null>(null);
  const products = useAdminProducts(query, page);

  if (products.isError) {
    const forbidden = products.error instanceof ApiError && products.error.status === 403;
    return (
      <Alert variant="destructive">
        <AlertDescription>
          {forbidden
            ? "You do not have permission to maintain products (PRODUCT_WRITE)."
            : products.error.message}
        </AlertDescription>
      </Alert>
    );
  }

  return (
    <div className="flex flex-col gap-6">
      <div className="flex flex-wrap items-center gap-3">
        <h1 className="text-2xl font-semibold tracking-tight">Products</h1>
        <form
          role="search"
          className="ml-auto flex gap-2"
          onSubmit={(event) => {
            event.preventDefault();
            const q = new FormData(event.currentTarget).get("q");
            setQuery(typeof q === "string" ? q.trim() : "");
            setPage(0);
          }}
        >
          <Input
            name="q"
            type="search"
            aria-label="Search SKU or name"
            placeholder="SKU or name"
            className="w-48"
          />
          <Button type="submit" variant="outline">
            Search
          </Button>
        </form>
        <Button onClick={() => setEditing("new")}>New product</Button>
      </div>

      {editing && (
        <ProductForm
          key={editing === "new" ? "new" : `${editing.id}:${editing.version}`}
          product={editing === "new" ? undefined : editing}
          onDone={() => setEditing(null)}
        />
      )}

      {products.isPending ? (
        <Skeleton className="h-48" />
      ) : products.data.content.length === 0 ? (
        <p className="text-sm text-muted-foreground">
          {query ? `No product matches “${query}”.` : "No products yet."}
        </p>
      ) : (
        <Table>
          <TableHeader>
            <TableRow>
              <TableHead>SKU</TableHead>
              <TableHead>Name</TableHead>
              <TableHead className="text-right">Price</TableHead>
              <TableHead>Status</TableHead>
              <TableHead className="text-right">Updated</TableHead>
              <TableHead />
            </TableRow>
          </TableHeader>
          <TableBody>
            {products.data.content.map((product) => (
              <TableRow key={product.id}>
                <TableCell className="font-mono text-xs">{product.sku}</TableCell>
                <TableCell className="font-medium">{product.name}</TableCell>
                <TableCell className="text-right tabular-nums">
                  {yen.format(product.price)}
                </TableCell>
                <TableCell>
                  <Badge variant={product.active ? "secondary" : "outline"}>
                    {product.active ? "Selling" : "Stopped"}
                  </Badge>
                </TableCell>
                <TableCell className="text-right">
                  {new Date(product.updatedAt).toLocaleString()}
                </TableCell>
                <TableCell className="text-right">
                  <Button
                    variant="outline"
                    size="sm"
                    aria-label={`Edit ${product.sku}`}
                    onClick={() => setEditing(product)}
                  >
                    Edit
                  </Button>
                </TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      )}

      {products.data && products.data.totalPages > 1 && (
        <div className="flex items-center justify-end gap-2 text-sm text-muted-foreground">
          {products.data.totalElements} products
          <Button variant="outline" disabled={page === 0} onClick={() => setPage(page - 1)}>
            Previous
          </Button>
          <Button
            variant="outline"
            disabled={page + 1 >= products.data.totalPages}
            onClick={() => setPage(page + 1)}
          >
            Next
          </Button>
        </div>
      )}
    </div>
  );
}

/** Adds a product, or edits one with the version it was loaded at (optimistic locking). */
function ProductForm({ product, onDone }: { product?: AdminProduct; onDone: () => void }) {
  const create = useCreateProduct();
  const update = useUpdateProduct();
  const mutation = product ? update : create;
  const error = mutation.error ?? undefined;
  const conflict = error instanceof ApiError && error.status === 409;

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    const body: ProductInput = {
      sku: String(form.get("sku")).trim().toUpperCase(),
      name: String(form.get("name")),
      // An empty box is not 0: NaN fails the generated schema as "Required."
      price: form.get("price") === "" ? Number.NaN : Number(form.get("price")),
      active: form.get("active") === "on",
    };
    const onSuccess = (saved: AdminProduct) => {
      toast.success(`${saved.sku} saved.`);
      onDone();
    };
    if (product) {
      update.mutate({ ...body, id: product.id, version: product.version }, { onSuccess });
    } else {
      create.mutate(body, { onSuccess });
    }
  }

  return (
    <Card>
      <CardHeader>
        <CardTitle>{product ? `Edit ${product.sku}` : "New product"}</CardTitle>
        <CardDescription>
          Products are never deleted. Turn off “Selling” to take one out of the shop.
        </CardDescription>
      </CardHeader>
      <CardContent>
        <form onSubmit={submit} noValidate aria-label={product ? "Edit product" : "New product"}>
          <FieldGroup>
            <TextField
              name="sku"
              label="SKU"
              hint="Upper-case letters, digits and hyphens, e.g. MUG-001."
              defaultValue={product?.sku}
              error={error}
            />
            <TextField name="name" label="Name" defaultValue={product?.name} error={error} />
            <TextField
              name="price"
              label="Price (yen)"
              type="number"
              min={0}
              max={10_000_000}
              defaultValue={product?.price}
              error={error}
            />
            <label className="flex items-center gap-2 text-sm">
              <input type="checkbox" name="active" defaultChecked={product?.active ?? true} />
              Selling
            </label>
            {error && !(error instanceof ApiError && error.problem.errors) && (
              <Alert variant="destructive">
                <AlertDescription>{error.message}</AlertDescription>
              </Alert>
            )}
            <div className="flex gap-2">
              <Button type="submit" disabled={mutation.isPending}>
                {product ? "Save" : "Add"}
              </Button>
              <Button type="button" variant="outline" onClick={onDone}>
                {conflict && product ? "Close and reload" : "Cancel"}
              </Button>
            </div>
          </FieldGroup>
        </form>
      </CardContent>
    </Card>
  );
}

function TextField({
  name,
  label,
  hint,
  error,
  ...input
}: {
  name: string;
  label: string;
  hint?: string;
  error?: Error;
} & Pick<React.ComponentProps<"input">, "type" | "min" | "max" | "defaultValue">) {
  const id = useId();
  const message = error instanceof ApiError ? error.fieldError(name) : undefined;
  return (
    <Field data-invalid={!!message}>
      <FieldLabel htmlFor={id}>{label}</FieldLabel>
      <Input id={id} name={name} required aria-invalid={!!message} {...input} />
      {message ? (
        <FieldError>{message}</FieldError>
      ) : (
        hint && <FieldDescription>{hint}</FieldDescription>
      )}
    </Field>
  );
}
