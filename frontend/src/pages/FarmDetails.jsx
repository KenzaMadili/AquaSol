import { Link, useParams } from "react-router";

function FarmDetails() {
  const { farmId } = useParams();

  return (
    <main className="page-content">
      <Link to="/farms">← Back to my farms</Link>
      <h1>Farm {farmId}</h1>
      <p className="page-status">Farm details coming soon.</p>
    </main>
  );
}

export default FarmDetails;