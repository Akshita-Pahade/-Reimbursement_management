export default function AuthShell({ title, subtitle, children }) {
  return (
    <div className="flex min-h-screen items-center justify-center p-6">
      <div className="rise w-full max-w-md">
        <p className="mb-6 text-center text-xl font-bold">ExpenseFlow</p>
        <div className="card p-7">
          <h1 className="text-2xl font-bold tracking-tight">{title}</h1>
          <p className="mb-6 mt-1.5 text-sm text-muted">{subtitle}</p>
          {children}
        </div>
      </div>
    </div>
  );
}
