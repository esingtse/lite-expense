export function Keypad({ onKey }: { onKey: (key: string) => void }) {
  const rows = [
    ['7', '8', '9', '⌫'],
    ['4', '5', '6', '+'],
    ['1', '2', '3', '-'],
    ['.', '0', 'C', '='],
  ];
  return (
    <div className="keypad">
      {rows.map((row) => (
        <div className="keypad-row" key={row.join('')}>
          {row.map((key) => {
            const operator = key === '+' || key === '-';
            const action = key === '⌫' || key === 'C';
            return (
              <button
                key={key}
                type="button"
                className={`key ${key === '=' ? 'equals' : ''} ${operator ? 'operator' : ''} ${action ? 'action' : ''}`}
                onClick={() => onKey(key)}
              >
                {key}
              </button>
            );
          })}
        </div>
      ))}
    </div>
  );
}
